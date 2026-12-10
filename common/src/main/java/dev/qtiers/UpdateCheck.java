package dev.qtiers;

import com.google.gson.JsonParser;

/** Asks GitHub once per launch whether a newer QTiers release exists; the version code shows it in chat. */
public final class UpdateCheck {
    private UpdateCheck() {}

    private static final String LATEST_API = "https://api.github.com/repos/Adrian1337afk/qtiers/releases/latest";
    public static final String DOWNLOAD_PAGE = "https://github.com/Adrian1337afk/qtiers/releases/latest";

    private static volatile String newer;

    /** Starts the check in the background; offline or rate-limited just means no notification. */
    public static void start(String current) {
        TierApi.fetchString(LATEST_API).thenAccept(body -> {
            String tag = JsonParser.parseString(body).getAsJsonObject().get("tag_name").getAsString();
            String latest = tag.startsWith("v") ? tag.substring(1) : tag;
            if (isNewer(latest, current)) newer = latest;
        }).exceptionally(e -> {
            QTiersLog.LOGGER.debug("Update check failed", e);
            return null;
        });
    }

    /** The newer version the first time it is asked for, then null, so the message shows once per launch. */
    public static String takeNewer() {
        String n = newer;
        newer = null;
        return n;
    }

    /** Compares dotted numbers, ignoring build metadata after '+': 1.6.10 > 1.6.9. */
    static boolean isNewer(String latest, String current) {
        String[] a = latest.split("\\+")[0].split("\\."), b = current.split("\\+")[0].split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? number(a[i]) : 0, y = i < b.length ? number(b[i]) : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    private static int number(String part) {
        String digits = part.replaceAll("\\D.*", "");
        return digits.isEmpty() ? 0 : Integer.parseInt(digits);
    }
}
