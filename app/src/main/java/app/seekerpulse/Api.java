package app.seekerpulse;

import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** CoinGecko Pro API + Solana JSON-RPC client. Key is user-supplied, stored on-device only. */
public final class Api {
    public static final String CG_BASE = "https://pro-api.coingecko.com/api/v3";
    public static final String DEFAULT_RPC = "https://api.mainnet-beta.solana.com";

    private Api() {}

    public static String get(String path, String apiKey) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(CG_BASE + path).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("Accept", "application/json");
        c.setRequestProperty("User-Agent", "SeekerPulse/1.0 (Android; Seeker)");
        if (apiKey != null && !apiKey.trim().isEmpty()) {
            c.setRequestProperty("x-cg-pro-api-key", apiKey.trim());
        }
        return read(c);
    }

    public static JSONObject rpc(String rpcUrl, String method, String paramsJson) throws Exception {
        String body = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"" + method + "\",\"params\":" + paramsJson + "}";
        HttpURLConnection c = (HttpURLConnection) new URL(rpcUrl).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        try (OutputStream os = c.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }
        return new JSONObject(read(c));
    }

    private static String read(HttpURLConnection c) throws Exception {
        int code = c.getResponseCode();
        BufferedReader r = new BufferedReader(new InputStreamReader(
            code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream(), StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line);
        r.close();
        if (code < 200 || code >= 300) {
            throw new Exception("HTTP " + code + ": " + sb.substring(0, Math.min(200, sb.length())));
        }
        return sb.toString();
    }
}
