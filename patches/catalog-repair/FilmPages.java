package com.kraptor;

import android.os.SystemClock;
import org.jsoup.nodes.Document;

/** Detail and Play request the same page. Keep only the most recent response for one minute. */
public final class FilmPages {
    private static String lastUrl;
    private static Document lastPlayers;
    private static long expires;

    public static synchronized void remember(String url, Document page) {
        if (url == null || !url.startsWith("https://filmmakinesi.to/") ||
                page.selectFirst("div.content h1.title") == null) return;
        lastUrl = url;
        lastPlayers = page;
        expires = SystemClock.elapsedRealtime() + 60_000L;
    }

    public static synchronized Document players(String data) {
        if (data == null || lastUrl == null || SystemClock.elapsedRealtime() >= expires) return null;
        return data.equals(lastUrl) ? lastPlayers : null;
    }
}
