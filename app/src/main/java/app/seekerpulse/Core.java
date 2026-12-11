package app.seekerpulse;

import java.util.Locale;

/** Pure logic, no Android imports — unit-tested on the desktop JVM (tests/CoreTest.java). */
public final class Core {
    private Core() {}

    public static boolean isBase58Address(String s) {
        if (s == null) return false;
        s = s.trim();
        if (s.length() < 32 || s.length() > 44) return false;
        String alphabet = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
        for (int i = 0; i < s.length(); i++) {
            if (alphabet.indexOf(s.charAt(i)) < 0) return false;
        }
        return true;
    }

    /** Extract a mint/wallet address from a solana: URI, a Solscan URL, or raw text. */
    public static String extractAddress(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (isBase58Address(t)) return t;
        String[] parts = t.split("[^1-9A-HJ-NP-Za-km-z]+");
        for (String p : parts) {
            if (isBase58Address(p)) return p;
        }
        return null;
    }

    public static boolean alertTriggered(double price, double threshold, boolean above) {
        if (price <= 0 || threshold <= 0) return false;
        return above ? price >= threshold : price <= threshold;
    }

    /**
     * SeekerPulse's own on-device token verdict (NOT a CoinGecko field).
     * Inputs come from CoinGecko Token Info + top-pool liquidity.
     * Returns {label, detail} where label is STEADY / CAUTION / RISKY.
     */
    public static String[] verdict(double gtScore, double top10Pct, boolean mintAuthorityActive,
                                   boolean freezeAuthorityActive, double liquidityUsd, long holders) {
        int risk = 0;
        StringBuilder why = new StringBuilder();
        if (mintAuthorityActive) { risk += 2; why.append("mint authority still active (supply can inflate); "); }
        if (freezeAuthorityActive) { risk += 2; why.append("freeze authority still active (your tokens can be frozen); "); }
        if (top10Pct >= 60) { risk += 2; why.append(String.format(Locale.US, "top 10 holders own %.0f%%; ", top10Pct)); }
        else if (top10Pct >= 40) { risk += 1; why.append(String.format(Locale.US, "top 10 holders own %.0f%%; ", top10Pct)); }
        if (liquidityUsd > 0 && liquidityUsd < 10000) { risk += 2; why.append("top-pool liquidity under $10k (hard to exit); "); }
        else if (liquidityUsd > 0 && liquidityUsd < 50000) { risk += 1; why.append("top-pool liquidity under $50k; "); }
        if (gtScore > 0 && gtScore < 40) { risk += 1; why.append(String.format(Locale.US, "GT Score %.0f is low; ", gtScore)); }
        if (holders > 0 && holders < 500) { risk += 1; why.append("fewer than 500 holders; "); }
        String label = risk >= 4 ? "RISKY" : (risk >= 2 ? "CAUTION" : "STEADY");
        String detail = why.length() == 0
            ? "No red flags from authority, concentration, liquidity, GT Score, or holder count."
            : why.toString().trim();
        if (detail.endsWith(";")) detail = detail.substring(0, detail.length() - 1) + ".";
        return new String[]{label, detail};
    }

    public static String fmtUsd(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "—";
        double a = Math.abs(v);
        if (a >= 1e9) return String.format(Locale.US, "$%.2fB", v / 1e9);
        if (a >= 1e6) return String.format(Locale.US, "$%.2fM", v / 1e6);
        if (a >= 1e3) return String.format(Locale.US, "$%,.0f", v);
        if (a >= 1) return String.format(Locale.US, "$%.2f", v);
        if (a >= 0.01) return String.format(Locale.US, "$%.4f", v);
        if (a > 0) return String.format(Locale.US, "$%.8f", v);
        return "$0";
    }

    public static String fmtPct(double v) {
        if (Double.isNaN(v)) return "—";
        return String.format(Locale.US, "%s%.2f%%", v >= 0 ? "+" : "", v);
    }

    public static String shortAddress(String s) {
        if (s == null || s.length() <= 12) return s == null ? "" : s;
        return s.substring(0, 6) + "…" + s.substring(s.length() - 6);
    }
}
