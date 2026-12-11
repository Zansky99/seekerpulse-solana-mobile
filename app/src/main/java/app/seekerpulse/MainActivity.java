package app.seekerpulse;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;
import java.util.concurrent.Executors;

/**
 * SeekerPulse — a native Android pocket companion for Solana on Seeker.
 * Pulse watchlist, trending pools, pre-buy token check, wallet balances and
 * price alerts, all powered by the CoinGecko API + Solana mainnet RPC.
 * No WebView: every screen is native Android views.
 */
public class MainActivity extends Activity {
    static final int BG = Color.rgb(11, 15, 20);
    static final int CARD = Color.rgb(21, 28, 36);
    static final int TEXT = Color.rgb(235, 240, 245);
    static final int MUTED = Color.rgb(148, 163, 178);
    static final int GREEN = Color.rgb(20, 241, 149);
    static final int PURPLE = Color.rgb(153, 69, 255);
    static final int RED = Color.rgb(255, 92, 92);
    static final String WATCH_IDS = "solana,jupiter-exchange-solana,bonk,dogwifcoin,pyth-network,raydium";
    static final String BONK = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263";

    SharedPreferences prefs;
    LinearLayout content;
    TextView status;
    String tab = "Pulse";
    final Handler main = new Handler(Looper.getMainLooper());
    final java.util.concurrent.ExecutorService pool = Executors.newFixedThreadPool(3);

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences(AlertReceiver.PREFS, MODE_PRIVATE);
        requestNotificationPermission();
        scheduleAlertChecks();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout header = row();
        header.setPadding(dp(16), dp(14), dp(16), dp(4));
        TextView title = text("◎ SeekerPulse", 22, TEXT, true);
        header.addView(title, weight());
        Button settings = chip("⚙ Key");
        settings.setOnClickListener(v -> settingsDialog());
        header.addView(settings);
        root.addView(header);

        status = text("", 12, MUTED, false);
        status.setPadding(dp(16), 0, dp(16), dp(6));
        root.addView(status);

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(4), dp(14), dp(20));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout nav = row();
        nav.setBackgroundColor(CARD);
        nav.setPadding(dp(6), dp(8), dp(6), dp(10));
        for (String name : new String[]{"Pulse", "Trending", "Check", "Wallet", "Alerts"}) {
            Button b = chip(name);
            b.setOnClickListener(v -> { tab = name; render(); });
            nav.addView(b, weight());
        }
        root.addView(nav);
        setContentView(root);

        handleIntent(getIntent());
        render();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIntent(intent);
        render();
    }

    /** solana: deep links, shared text and QR scans land on the Check tab. */
    void handleIntent(Intent intent) {
        if (intent == null) return;
        String incoming = null;
        if (Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            incoming = intent.getData().toString();
        } else if (Intent.ACTION_SEND.equals(intent.getAction())) {
            incoming = intent.getStringExtra(Intent.EXTRA_TEXT);
        }
        String addr = Core.extractAddress(incoming);
        if (addr != null) {
            prefs.edit().putString("check_mint", addr).apply();
            tab = "Check";
        }
    }

    String apiKey() { return prefs.getString("api_key", ""); }
    String rpcUrl() { return prefs.getString("rpc_url", Api.DEFAULT_RPC); }
    boolean hasKey() { return !apiKey().trim().isEmpty(); }

    void render() {
        content.removeAllViews();
        status.setText(hasKey()
            ? "Live data by CoinGecko API · Solana mainnet"
            : "Sample data shown — tap ⚙ Key and paste your CoinGecko API key for live data");
        switch (tab) {
            case "Trending": renderTrending(); break;
            case "Check": renderCheck(); break;
            case "Wallet": renderWallet(); break;
            case "Alerts": renderAlerts(); break;
            default: renderPulse(); break;
        }
        TextView foot = text("Data by CoinGecko API · Solana mainnet RPC · Not financial advice", 11, MUTED, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(16), 0, 0);
        content.addView(foot);
    }

    // ---------- Pulse ----------
    void renderPulse() {
        content.addView(heading("Solana pulse"));
        LinearLayout hero = card();
        TextView heroPrice = text("SOL  …", 30, TEXT, true);
        TextView heroChange = text("Loading CoinGecko markets…", 14, MUTED, false);
        SparkView spark = new SparkView(this);
        hero.addView(heroPrice);
        hero.addView(heroChange);
        hero.addView(spark, new LinearLayout.LayoutParams(-1, dp(110)));
        content.addView(hero);
        content.addView(heading("Watchlist — tap a token to set an alert"));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        content.addView(list);

        if (!hasKey()) { fillPulseSample(heroPrice, heroChange, spark, list); return; }
        pool.execute(() -> {
            try {
                JSONArray markets = new JSONArray(Api.get(
                    "/coins/markets?vs_currency=usd&ids=" + WATCH_IDS
                    + "&sparkline=true&price_change_percentage=24h,7d", apiKey()));
                main.post(() -> fillPulse(markets, heroPrice, heroChange, spark, list));
            } catch (Exception e) {
                main.post(() -> { heroChange.setText("CoinGecko error: " + e.getMessage()); });
            }
        });
    }

    void fillPulse(JSONArray markets, TextView heroPrice, TextView heroChange, SparkView spark, LinearLayout list) {
        try {
            for (int i = 0; i < markets.length(); i++) {
                JSONObject c = markets.getJSONObject(i);
                String symbol = c.getString("symbol").toUpperCase(Locale.US);
                double price = c.optDouble("current_price", 0);
                double ch24 = c.optDouble("price_change_percentage_24h", 0);
                if ("SOL".equals(symbol)) {
                    heroPrice.setText("SOL  " + Core.fmtUsd(price));
                    double ch7 = c.optDouble("price_change_percentage_7d_in_currency", 0);
                    heroChange.setText("24h " + Core.fmtPct(ch24) + "   ·   7d " + Core.fmtPct(ch7)
                        + "   ·   mcap " + Core.fmtUsd(c.optDouble("market_cap", 0)));
                    heroChange.setTextColor(ch24 >= 0 ? GREEN : RED);
                    JSONArray sp = c.getJSONObject("sparkline_in_7d").getJSONArray("price");
                    double[] pts = new double[sp.length()];
                    for (int j = 0; j < sp.length(); j++) pts[j] = sp.getDouble(j);
                    spark.setPoints(pts, ch24 >= 0);
                }
                LinearLayout r = card();
                LinearLayout line = row();
                line.addView(text(symbol, 17, TEXT, true), weight());
                line.addView(text(Core.fmtUsd(price), 16, TEXT, false));
                TextView pct = text("  " + Core.fmtPct(ch24), 14, ch24 >= 0 ? GREEN : RED, true);
                line.addView(pct);
                r.addView(line);
                r.addView(text(c.optString("name") + " · vol 24h " + Core.fmtUsd(c.optDouble("total_volume", 0)), 12, MUTED, false));
                String id = c.getString("id");
                r.setOnClickListener(v -> alertDialog(symbol, "coin", id, price));
                list.addView(r);
            }
        } catch (Exception e) {
            heroChange.setText("Parse error: " + e.getMessage());
        }
    }

    void fillPulseSample(TextView heroPrice, TextView heroChange, SparkView spark, LinearLayout list) {
        heroPrice.setText("SOL  $57.54");
        heroChange.setText("Sample snapshot (11 Dec 2026) — add your key for live prices");
        double[] pts = new double[48];
        for (int i = 0; i < pts.length; i++) pts[i] = 62 - i * 0.09 + Math.sin(i / 4.0) * 1.2;
        spark.setPoints(pts, false);
        String[][] sample = {{"JUP", "$0.1899", "-7.58%"}, {"BONK", "$0.00000186", "-1.57%"},
            {"WIF", "$0.1154", "-2.02%"}, {"PYTH", "$0.0406", "-4.12%"}, {"RAY", "$1.15", "-4.19%"}};
        for (String[] s : sample) {
            LinearLayout r = card();
            LinearLayout line = row();
            line.addView(text(s[0], 17, TEXT, true), weight());
            line.addView(text(s[1] + "  " + s[2], 15, RED, false));
            r.addView(line);
            list.addView(r);
        }
    }

    // ---------- Trending ----------
    void renderTrending() {
        content.addView(heading("Trending Solana pools"));
        content.addView(text("DEX pools ranked by CoinGecko onchain activity. Tap a pool to check its token.", 13, MUTED, false));
        LinearLayout toggles = row();
        Button trending = chip("🔥 Trending");
        Button fresh = chip("✨ New pools");
        toggles.addView(trending, weight());
        toggles.addView(fresh, weight());
        content.addView(toggles);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        content.addView(list);
        trending.setOnClickListener(v -> loadPools(list, "trending_pools"));
        fresh.setOnClickListener(v -> loadPools(list, "new_pools"));
        loadPools(list, "trending_pools");
    }

    void loadPools(LinearLayout list, String kind) {
        list.removeAllViews();
        if (!hasKey()) {
            list.addView(text("Add your CoinGecko API key (⚙ Key) to load live pools.", 14, MUTED, false));
            return;
        }
        list.addView(text("Loading pools…", 14, MUTED, false));
        pool.execute(() -> {
            try {
                JSONObject r = new JSONObject(Api.get("/onchain/networks/solana/" + kind + "?page=1", apiKey()));
                JSONArray data = r.getJSONArray("data");
                main.post(() -> {
                    list.removeAllViews();
                    for (int i = 0; i < Math.min(data.length(), 15); i++) {
                        try {
                            JSONObject p = data.getJSONObject(i);
                            JSONObject a = p.getJSONObject("attributes");
                            double ch24 = a.getJSONObject("price_change_percentage").optDouble("h24", 0);
                            LinearLayout card = card();
                            LinearLayout line = row();
                            line.addView(text(a.optString("name", "?"), 16, TEXT, true), weight());
                            line.addView(text(Core.fmtPct(ch24), 15, ch24 >= 0 ? GREEN : RED, true));
                            card.addView(line);
                            card.addView(text("Liquidity " + Core.fmtUsd(a.optDouble("reserve_in_usd", 0))
                                + " · Vol 24h " + Core.fmtUsd(a.getJSONObject("volume_usd").optDouble("h24", 0))
                                + " · " + a.optString("dex_id", ""), 12, MUTED, false));
                            String baseMint = p.getJSONObject("relationships").getJSONObject("base_token")
                                .getJSONObject("data").getString("id").replace("solana_", "");
                            card.setOnClickListener(v -> {
                                prefs.edit().putString("check_mint", baseMint).apply();
                                tab = "Check";
                                render();
                            });
                            list.addView(card);
                        } catch (Exception ignored) { }
                    }
                });
            } catch (Exception e) {
                main.post(() -> { list.removeAllViews(); list.addView(text("Error: " + e.getMessage(), 14, RED, false)); });
            }
        });
    }

    // ---------- Token check ----------
    void renderCheck() {
        content.addView(heading("Pre-buy token check"));
        content.addView(text("Paste a Solana mint address (or scan / share one into SeekerPulse). "
            + "We pull CoinGecko token info — GT Score, holders, mint & freeze authority — plus top-pool "
            + "liquidity, then compute SeekerPulse's own verdict on-device.", 13, MUTED, false));
        EditText input = input("Mint address, e.g. BONK " + Core.shortAddress(BONK));
        input.setText(prefs.getString("check_mint", ""));
        content.addView(input);
        LinearLayout buttons = row();
        Button check = primary("Check token");
        Button scan = chip("📷 Scan QR");
        Button example = chip("Try BONK");
        buttons.addView(check, weight());
        buttons.addView(scan, weight());
        buttons.addView(example, weight());
        content.addView(buttons);
        LinearLayout result = new LinearLayout(this);
        result.setOrientation(LinearLayout.VERTICAL);
        content.addView(result);
        example.setOnClickListener(v -> { input.setText(BONK); runCheck(BONK, result); });
        check.setOnClickListener(v -> {
            String addr = Core.extractAddress(input.getText().toString());
            if (addr == null) { toast("That doesn't look like a Solana address"); return; }
            prefs.edit().putString("check_mint", addr).apply();
            runCheck(addr, result);
        });
        scan.setOnClickListener(v -> {
            try {
                Intent i = new Intent("com.google.zxing.client.android.SCAN");
                i.putExtra("SCAN_MODE", "QR_CODE_MODE");
                startActivityForResult(i, 42);
            } catch (Exception e) {
                toast("No QR scanner found — paste the mint instead");
            }
        });
        String saved = prefs.getString("check_mint", "");
        if (Core.isBase58Address(saved)) runCheck(saved, result);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 42 && resultCode == RESULT_OK && data != null) {
            String addr = Core.extractAddress(data.getStringExtra("SCAN_RESULT"));
            if (addr != null) {
                prefs.edit().putString("check_mint", addr).apply();
                tab = "Check";
                render();
            } else toast("QR didn't contain a Solana address");
        }
    }

    void runCheck(String mint, LinearLayout result) {
        result.removeAllViews();
        if (!hasKey()) {
            result.addView(text("Add your CoinGecko API key (⚙ Key) to run a live check.", 14, MUTED, false));
            return;
        }
        result.addView(text("Checking " + Core.shortAddress(mint) + " on CoinGecko…", 14, MUTED, false));
        pool.execute(() -> {
            try {
                JSONObject info = new JSONObject(Api.get(
                    "/onchain/networks/solana/tokens/" + mint + "/info", apiKey()))
                    .getJSONObject("data").getJSONObject("attributes");
                JSONObject tok = new JSONObject(Api.get(
                    "/onchain/networks/solana/tokens/" + mint + "?include=top_pools", apiKey()));
                JSONObject ta = tok.getJSONObject("data").getJSONObject("attributes");
                double liquidity = 0;
                JSONArray included = tok.optJSONArray("included");
                if (included != null && included.length() > 0) {
                    liquidity = included.getJSONObject(0).getJSONObject("attributes")
                        .optDouble("reserve_in_usd", 0);
                }
                final double liq = liquidity;
                main.post(() -> showCheck(mint, info, ta, liq, result));
            } catch (Exception e) {
                main.post(() -> { result.removeAllViews();
                    result.addView(text("Check failed: " + e.getMessage(), 14, RED, false)); });
            }
        });
    }

    void showCheck(String mint, JSONObject info, JSONObject ta, double liquidity, LinearLayout result) {
        result.removeAllViews();
        try {
            JSONObject holders = info.optJSONObject("holders");
            long holderCount = holders == null ? 0 : holders.optLong("count", 0);
            double top10 = 0;
            if (holders != null && holders.optJSONObject("distribution_percentage") != null) {
                top10 = holders.getJSONObject("distribution_percentage").optDouble("top_10", 0);
            }
            boolean mintAuth = !"no".equalsIgnoreCase(info.optString("mint_authority", "no"))
                && !info.isNull("mint_authority");
            boolean freezeAuth = !"no".equalsIgnoreCase(info.optString("freeze_authority", "no"))
                && !info.isNull("freeze_authority");
            double gt = info.optDouble("gt_score", 0);
            String[] verdict = Core.verdict(gt, top10, mintAuth, freezeAuth, liquidity, holderCount);
            int verdictColor = "STEADY".equals(verdict[0]) ? GREEN
                : ("CAUTION".equals(verdict[0]) ? Color.rgb(255, 190, 60) : RED);

            LinearLayout card = card();
            card.addView(text(info.optString("name", "Token") + " (" + info.optString("symbol", "") + ")", 20, TEXT, true));
            card.addView(text("Price " + Core.fmtUsd(ta.optDouble("price_usd", 0))
                + " · FDV " + Core.fmtUsd(ta.optDouble("fdv_usd", 0)), 14, TEXT, false));
            TextView v = text("Verdict: " + verdict[0], 18, verdictColor, true);
            v.setPadding(0, dp(8), 0, dp(2));
            card.addView(v);
            card.addView(text(verdict[1], 13, MUTED, false));
            card.addView(text("SeekerPulse verdict is computed on-device from CoinGecko data; it is not a CoinGecko field.", 11, MUTED, false));
            card.addView(text(String.format(Locale.US,
                "GT Score %.0f · Holders %,d · Top-10 %.1f%%\nMint authority: %s · Freeze authority: %s\nTop-pool liquidity %s · Vol 24h %s",
                gt, holderCount, top10,
                mintAuth ? "ACTIVE ⚠" : "renounced ✓",
                freezeAuth ? "ACTIVE ⚠" : "renounced ✓",
                Core.fmtUsd(liquidity),
                Core.fmtUsd(ta.optJSONObject("volume_usd") == null ? 0
                    : ta.getJSONObject("volume_usd").optDouble("h24", 0))), 13, TEXT, false));
            LinearLayout buttons = row();
            Button alert = chip("🔔 Alert");
            alert.setOnClickListener(x -> alertDialog(info.optString("symbol", "Token"), "mint", mint,
                ta.optDouble("price_usd", 0)));
            Button solscan = chip("Solscan ↗");
            solscan.setOnClickListener(x -> openUrl("https://solscan.io/token/" + mint));
            Button wallet = chip("Open in wallet");
            wallet.setOnClickListener(x -> openUrl("solana:" + mint));
            buttons.addView(alert, weight());
            buttons.addView(solscan, weight());
            buttons.addView(wallet, weight());
            card.addView(buttons);
            result.addView(card);
        } catch (Exception e) {
            result.addView(text("Parse error: " + e.getMessage(), 14, RED, false));
        }
    }

    // ---------- Wallet ----------
    void renderWallet() {
        content.addView(heading("Wallet snapshot"));
        content.addView(text("Read-only: paste any Solana wallet to see its top holdings by value "
            + "(CoinGecko wallet balances) cross-checked against Solana RPC. On Seeker, "
            + "\"Open in wallet\" routes the solana: link to your Seed Vault wallet.", 13, MUTED, false));
        EditText input = input("Wallet address");
        input.setText(prefs.getString("wallet", ""));
        content.addView(input);
        Button load = primary("Load wallet");
        content.addView(load);
        LinearLayout result = new LinearLayout(this);
        result.setOrientation(LinearLayout.VERTICAL);
        content.addView(result);
        load.setOnClickListener(v -> {
            String addr = Core.extractAddress(input.getText().toString());
            if (addr == null) { toast("That doesn't look like a Solana address"); return; }
            prefs.edit().putString("wallet", addr).apply();
            loadWallet(addr, result);
        });
    }

    void loadWallet(String addr, LinearLayout result) {
        result.removeAllViews();
        if (!hasKey()) {
            result.addView(text("Add your CoinGecko API key (⚙ Key) to load balances.", 14, MUTED, false));
            return;
        }
        result.addView(text("Loading balances…", 14, MUTED, false));
        pool.execute(() -> {
            try {
                JSONObject bal = new JSONObject(Api.get(
                    "/onchain/wallets/" + addr + "/balances?networks=solana", apiKey()))
                    .getJSONObject("data").getJSONObject("attributes");
                JSONObject slot = Api.rpc(rpcUrl(), "getSlot", "[]");
                JSONObject lamports = Api.rpc(rpcUrl(), "getBalance", "[\"" + addr + "\"]");
                main.post(() -> {
                    result.removeAllViews();
                    try {
                        LinearLayout card = card();
                        card.addView(text(Core.shortAddress(addr), 17, TEXT, true));
                        card.addView(text("Total value " + Core.fmtUsd(bal.optDouble("total_value_usd", 0))
                            + " · " + bal.optInt("total_holdings", 0) + " holdings", 15, GREEN, true));
                        double sol = lamports.getJSONObject("result").optDouble("value", 0) / 1e9;
                        card.addView(text(String.format(Locale.US,
                            "RPC check: %.4f SOL · slot %,d", sol, slot.optLong("result", 0)), 12, MUTED, false));
                        result.addView(card);
                        JSONArray balances = bal.optJSONArray("balances");
                        if (balances != null) {
                            for (int i = 0; i < Math.min(balances.length(), 10); i++) {
                                JSONObject b = balances.getJSONObject(i);
                                LinearLayout r = card();
                                LinearLayout line = row();
                                line.addView(text(b.optString("symbol", "?"), 16, TEXT, true), weight());
                                line.addView(text(Core.fmtUsd(b.optDouble("value_usd", 0)), 15, TEXT, false));
                                r.addView(line);
                                r.addView(text(b.optString("name", "") + " · balance "
                                    + b.optString("balance", ""), 12, MUTED, false));
                                result.addView(r);
                            }
                        }
                        LinearLayout buttons = row();
                        Button open = chip("Open in wallet");
                        open.setOnClickListener(x -> openUrl("solana:" + addr));
                        Button solscan = chip("Solscan ↗");
                        solscan.setOnClickListener(x -> openUrl("https://solscan.io/account/" + addr));
                        buttons.addView(open, weight());
                        buttons.addView(solscan, weight());
                        result.addView(buttons);
                    } catch (Exception e) {
                        result.addView(text("Parse error: " + e.getMessage(), 14, RED, false));
                    }
                });
            } catch (Exception e) {
                main.post(() -> { result.removeAllViews();
                    result.addView(text("Wallet load failed: " + e.getMessage(), 14, RED, false)); });
            }
        });
    }

    // ---------- Alerts ----------
    void renderAlerts() {
        content.addView(heading("Price alerts"));
        content.addView(text("Checked in the background every ~15 minutes via AlarmManager. "
            + "A notification fires once when your threshold is crossed, then the alert disables itself. "
            + "Set alerts from Pulse (tap a token) or Token Check.", 13, MUTED, false));
        try {
            JSONArray alerts = new JSONArray(prefs.getString("alerts", "[]"));
            if (alerts.length() == 0) {
                content.addView(text("No alerts yet. Tap a token on Pulse to create one.", 14, MUTED, false));
            }
            for (int i = 0; i < alerts.length(); i++) {
                JSONObject a = alerts.getJSONObject(i);
                LinearLayout card = card();
                boolean enabled = a.optBoolean("enabled", true);
                card.addView(text((enabled ? "🔔 " : "✓ ") + a.optString("label") + " "
                    + (a.optBoolean("above") ? "≥ " : "≤ ") + Core.fmtUsd(a.optDouble("threshold")),
                    16, enabled ? TEXT : MUTED, true));
                card.addView(text(enabled ? "Watching — checked every ~15 min" : "Fired / disabled · tap to delete",
                    12, MUTED, false));
                final int idx = i;
                card.setOnClickListener(v -> {
                    try {
                        JSONArray arr = new JSONArray(prefs.getString("alerts", "[]"));
                        arr.remove(idx);
                        prefs.edit().putString("alerts", arr.toString()).apply();
                        render();
                    } catch (Exception ignored) { }
                });
                content.addView(card);
            }
        } catch (Exception e) {
            content.addView(text("Alerts error: " + e.getMessage(), 14, RED, false));
        }
        Button checkNow = primary("Check alerts now");
        checkNow.setOnClickListener(v -> pool.execute(() -> {
            try {
                AlertReceiver.check(this);
                main.post(() -> { toast("Alerts checked"); render(); });
            } catch (Exception e) {
                main.post(() -> toast("Check failed: " + e.getMessage()));
            }
        }));
        content.addView(checkNow);
    }

    void alertDialog(String label, String kind, String id, double currentPrice) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), 0);
        box.addView(text(label + " now " + Core.fmtUsd(currentPrice), 14, MUTED, false));
        EditText threshold = input("Threshold in USD");
        threshold.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (currentPrice > 0) threshold.setText(String.format(Locale.US, "%.6g", currentPrice));
        box.addView(threshold);
        new AlertDialog.Builder(this)
            .setTitle("Price alert — " + label)
            .setView(box)
            .setPositiveButton("Alert me above", (d, w) -> saveAlert(label, kind, id, threshold, true))
            .setNegativeButton("Alert me below", (d, w) -> saveAlert(label, kind, id, threshold, false))
            .setNeutralButton("Cancel", null)
            .show();
    }

    void saveAlert(String label, String kind, String id, EditText threshold, boolean above) {
        try {
            double value = Double.parseDouble(threshold.getText().toString().trim());
            JSONArray alerts = new JSONArray(prefs.getString("alerts", "[]"));
            JSONObject a = new JSONObject();
            a.put("label", label);
            a.put("kind", kind);
            a.put("id", id);
            a.put("above", above);
            a.put("threshold", value);
            a.put("enabled", true);
            alerts.put(a);
            prefs.edit().putString("alerts", alerts.toString()).apply();
            toast("Alert set: " + label + (above ? " ≥ " : " ≤ ") + Core.fmtUsd(value));
            tab = "Alerts";
            render();
        } catch (Exception e) {
            toast("Enter a valid USD threshold");
        }
    }

    void scheduleAlertChecks() {
        try {
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            Intent i = new Intent(this, AlertReceiver.class);
            PendingIntent pi = PendingIntent.getBroadcast(this, 7, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + 15 * 60 * 1000L, 15 * 60 * 1000L, pi);
        } catch (Exception ignored) { }
    }

    void requestNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
    }

    // ---------- Settings ----------
    void settingsDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), 0);
        box.addView(text("Your CoinGecko API key stays on this device (SharedPreferences) "
            + "and is only sent to pro-api.coingecko.com. Hackathon builders: use your Analyst key.", 13, MUTED, false));
        EditText key = input("CoinGecko Pro API key");
        key.setText(apiKey());
        box.addView(key);
        EditText rpc = input("Solana RPC URL");
        rpc.setText(rpcUrl());
        box.addView(rpc);
        new AlertDialog.Builder(this)
            .setTitle("Settings")
            .setView(box)
            .setPositiveButton("Save", (d, w) -> {
                prefs.edit().putString("api_key", key.getText().toString().trim())
                    .putString("rpc_url", rpc.getText().toString().trim()).apply();
                toast("Saved");
                render();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    // ---------- UI helpers ----------
    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, -2, 1f); }
    TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(2), 0, dp(2));
        return t;
    }
    TextView heading(String s) {
        TextView t = text(s, 20, TEXT, true);
        t.setPadding(0, dp(10), 0, dp(6));
        return t;
    }
    LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(16));
        l.setBackground(bg);
        l.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(5), 0, dp(5));
        l.setLayoutParams(p);
        return l;
    }
    Button chip(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextColor(TEXT);
        b.setTextSize(13);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(31, 41, 53));
        bg.setCornerRadius(dp(20));
        b.setBackground(bg);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(dp(3), dp(4), dp(3), dp(4));
        b.setLayoutParams(p);
        return b;
    }
    Button primary(String s) {
        Button b = chip(s);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(PURPLE);
        bg.setCornerRadius(dp(20));
        b.setBackground(bg);
        b.setTextColor(Color.WHITE);
        return b;
    }
    EditText input(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setTextColor(TEXT);
        e.setSingleLine(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(14));
        e.setBackground(bg);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(6), 0, dp(6));
        e.setLayoutParams(p);
        return e;
    }
    void openUrl(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { toast("No app can open " + url); }
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
