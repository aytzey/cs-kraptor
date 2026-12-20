package com.kraptor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.nodes.Document;

public final class BelgeselPages {
    private static final Pattern EPISODE = Pattern.compile("[?&]bolum=([1-9][0-9]*)(?:[&#]|$)");
    private static final Pattern VIDEO = Pattern.compile("https://belgeselx\\.com/video/data/\\w+\\.php\\?id=([1-9][0-9]*)(?:&|$)");
    private static final Pattern RELAY = Pattern.compile("https://belgeselx\\.com/video/belgeselx([23]?)\\.php\\?.+");
    private static final Pattern MEDIA = Pattern.compile("https://(?:[a-zA-Z0-9-]+\\.)*(?:googleusercontent\\.com|bp\\.blogspot\\.com)/");

    public static boolean mediaUrl(String url) {
        return MEDIA.matcher(url).lookingAt() && !url.contains("profile/picture");
    }

    public static String episodeId(String data) {
        // Episode data is href|onclickId. The href can repeat the ID or just be "#".
        int separator = data.lastIndexOf('|');
        String id = data.substring(separator + 1);
        if (id.matches("[1-9][0-9]*")) return id;
        Matcher query = EPISODE.matcher(separator < 0 ? data : data.substring(0, separator));
        return query.find() ? query.group(1) : null;
    }

    public static String movieData(String url, Document page) {
        if (episodeId(url) != null) return url;
        Matcher video = VIDEO.matcher(page.select("meta[property=og:video]").attr("content"));
        return video.find() ? url + "|" + video.group(1) : url;
    }

    public static int quality(String url) {
        Matcher relay = RELAY.matcher(url);
        if (!relay.matches()) return 0;
        switch (relay.group(1)) {
            case "3": return 1080;
            case "2": return 720;
            default: return 480;
        }
    }
}
