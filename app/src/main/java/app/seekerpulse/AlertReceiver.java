package app.seekerpulse;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Background price-alert checker. AlarmManager wakes this every ~15 minutes;
 * it reads alerts from SharedPreferences, fetches live prices from CoinGecko,
 * and posts a notification when a threshold is crossed. Fired alerts disable
 * themselves so the user is not spammed.
 */
public class AlertReceiver extends BroadcastReceiver {
    public static final String PREFS = "seekerpulse";
    public static final String CHANNEL = "price_alerts";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        final PendingResult pending = goAsync();
        new Thread(() -> {
            try { check(ctx); } catch (Exception ignored) { }
            pending.finish();
        }).start();
    }

    static void check(Context ctx) throws Exception {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String key = prefs.getString("api_key", "");
        JSONArray alerts = new JSONArray(prefs.getString("alerts", "[]"));
        boolean changed = false;
        for (int i = 0; i < alerts.length(); i++) {
            JSONObject a = alerts.getJSONObject(i);
            if (!a.optBoolean("enabled", true)) continue;
            double price = fetchPrice(a, key);
            if (price > 0 && Core.alertTriggered(price, a.getDouble("threshold"), a.getBoolean("above"))) {
                notify(ctx, a, price);
                a.put("enabled", false);
                a.put("fired_at", System.currentTimeMillis());
                changed = true;
            }
        }
        if (changed) prefs.edit().putString("alerts", alerts.toString()).apply();
    }

    static double fetchPrice(JSONObject alert, String key) throws Exception {
        if ("mint".equals(alert.optString("kind"))) {
            String mint = alert.getString("id");
            JSONObject r = new JSONObject(Api.get(
                "/onchain/simple/networks/solana/token_price/" + mint, key));
            JSONObject prices = r.getJSONObject("data").getJSONObject("attributes")
                .getJSONObject("token_prices");
            return prices.optDouble(mint, prices.optDouble(mint.toLowerCase(), 0));
        }
        String id = alert.getString("id");
        JSONObject r = new JSONObject(Api.get("/simple/price?ids=" + id + "&vs_currencies=usd", key));
        return r.getJSONObject(id).optDouble("usd", 0);
    }

    private static void notify(Context ctx, JSONObject alert, double price) throws Exception {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(
            CHANNEL, "Price alerts", NotificationManager.IMPORTANCE_HIGH));
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, (int) System.currentTimeMillis(),
            open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String text = alert.getString("label") + " is " + Core.fmtUsd(price) + " — crossed your "
            + (alert.getBoolean("above") ? "above " : "below ") + Core.fmtUsd(alert.getDouble("threshold"))
            + " alert. Data by CoinGecko API.";
        Notification n = new Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("SeekerPulse price alert")
            .setContentText(text)
            .setStyle(new Notification.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build();
        nm.notify((int) (System.currentTimeMillis() % 100000), n);
    }
}
