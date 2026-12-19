package com.kraptor;

import android.net.Uri;
import com.lagradost.cloudstream3.utils.ExtractorLink;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import kotlin.jvm.functions.Function1;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/** CloudStream can supply its own extractor. Adjust the final link just before playback. */
public final class DiziMomLinks implements Function1<ExtractorLink, Object> {
    private final Function1<ExtractorLink, Object> next;

    public DiziMomLinks(Function1<ExtractorLink, Object> next) {
        this.next = next;
    }

    // Resolve only the selected episode, never another series page.
    public static String series(String page, Document doc) {
        if (page.contains("/diziler/")) return null;
        Element link = doc.selectFirst(".infocontent a[href*=/diziler/], div#benzerli a[href*=/diziler/]");
        if (link == null) return null;
        try {
            URI source = URI.create(page);
            URI target = source.resolve(link.attr("href"));
            if ("https".equals(target.getScheme()) && source.getHost() != null
                    && source.getHost().equals(target.getHost()) && target.getPort() == -1
                    && target.getUserInfo() == null && target.getRawPath().matches("/diziler/[^/]+/?"))
                return target.toString();
        } catch (IllegalArgumentException ignored) {}
        return null;
    }

    @Override public Object invoke(ExtractorLink link) {
        if (!"video.twimg.com".equalsIgnoreCase(Uri.parse(link.getUrl()).getHost())) return next.invoke(link);
        Map<String,String> headers = new HashMap<>();
        for (Map.Entry<String,String> h : link.getHeaders().entrySet())
            if (!"Referer".equalsIgnoreCase(h.getKey())) headers.put(h.getKey(), h.getValue());
        return next.invoke(new ExtractorLink(link.getSource(), link.getName(), link.getUrl(), "",
            link.getQuality(), link.getType(), headers, link.getExtractorData()));
    }
}
