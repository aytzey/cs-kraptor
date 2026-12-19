package com.kraptor;

import com.lagradost.cloudstream3.Episode;
import com.lagradost.cloudstream3.MainAPI;
import com.lagradost.cloudstream3.MainAPIKt;
import com.lagradost.cloudstream3.utils.ExtractorLink;
import com.lagradost.cloudstream3.utils.ExtractorLinkType;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

public final class Tv8Pages {
    private static final String SITE = "https://www.tv8.com.tr";

    // The existing home and search parsers both expect grouped navigation links.
    public static Document catalog(Document doc) {
        for (String group : new String[]{"Yarışmalar", "Diziler", "Programlar"}) {
            Element menu = doc.body().appendElement("li").addClass("dropdown");
            menu.appendElement("a").addClass("dropdown-toggle").attr("title", group).text(group);
            Element list = menu.appendElement("ul").addClass("clearfix");
            for (Element card : doc.select("main article.now-program-thumb")) {
                Element kind = card.selectFirst(".now-thumb-desc");
                Element link = card.selectFirst("a.now-thumb-img[href]");
                Element img = card.selectFirst("img[alt]");
                if (kind == null || link == null || img == null || !group.startsWith(kind.text().split(" ")[0])) continue;
                list.appendElement("li").appendElement("a").attr("href", link.attr("href"))
                    .attr("data-title", img.attr("alt")).attr("data-image", img.attr("src"));
            }
        }
        return doc;
    }

    public static List<Episode> episodes(MainAPI api, Document doc) {
        List<Episode> items = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Element link : doc.select("main a.now-thumb-img[href$=-video.htm]")) {
            String path = link.attr("href");
            Element img = link.selectFirst("img[alt]");
            if (img == null || !path.matches("/[a-z0-9-]+/[a-z0-9-]+-video\\.htm") || !seen.add(path)) continue;
            final String name = img.attr("alt");
            items.add(MainAPIKt.newEpisode(api, SITE + path, new Function1<Episode, Unit>() {
                public Unit invoke(Episode episode) {
                    episode.setName(name);
                    return Unit.INSTANCE;
                }
            }));
        }
        return items;
    }

    public static Boolean play(String page, Function1<ExtractorLink, Object> callback) {
        if (!page.startsWith(SITE + "/")) return false;
        try {
            Element meta = Jsoup.connect(page).followRedirects(false).timeout(12000).get()
                .selectFirst("meta[property=og:video]");
            if (meta == null) return false;
            String url = meta.attr("content");
            if (!url.startsWith("https://video-cdn.tv8.com.tr/") || !url.contains(".m3u8")) return false;
            callback.invoke(new ExtractorLink("Tv8", "Tv8", url, SITE + "/", 0, ExtractorLinkType.M3U8,
                Collections.emptyMap(), null));
            return true;
        } catch (IOException unavailable) {
            return false;
        }
    }
}
