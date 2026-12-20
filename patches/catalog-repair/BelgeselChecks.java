package com.kraptor;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

public class BelgeselChecks {
    public static void main(String[] args) {
        String site = "https://belgeselx.com/";
        String title = site + "belgesel/inside-9-11";
        assert "12658".equals(BelgeselPages.episodeId(title + "?bolum=12658|12658"));
        assert "12659".equals(BelgeselPages.episodeId(title + "?bolum=12658|12659"));
        assert "12658".equals(BelgeselPages.episodeId(title + "?s=2&bolum=12658&x=1"));
        assert "17877".equals(BelgeselPages.episodeId("#|17877"));
        assert BelgeselPages.episodeId(title) == null;
        assert BelgeselPages.episodeId(title + "?bolum=12x|0") == null;
        Document page = Jsoup.parse("<meta property='og:video' content='" + site + "video/data/1.php?id=17877&sira=1'>");
        assert "17877".equals(BelgeselPages.episodeId(BelgeselPages.movieData(title, page)));
        assert "12658".equals(BelgeselPages.episodeId(BelgeselPages.movieData(title + "?bolum=12658", page)));
        String player = site + "video/belgeselx";
        assert BelgeselPages.quality(player + "3.php?id=1") == 1080;
        assert BelgeselPages.quality(player + "2.php?id=1") == 720;
        assert BelgeselPages.quality(player + ".php?id=1") == 480;
        assert BelgeselPages.quality("https://example.org/?url=" + player + "3.php?id=1") == 0;
        assert BelgeselPages.mediaUrl("https://3.bp.blogspot.com/movie");
        assert BelgeselPages.mediaUrl("https://lh3.googleusercontent.com/video");
        assert !BelgeselPages.mediaUrl("https://lh3.googleusercontent.com/profile/picture");
        assert !BelgeselPages.mediaUrl("https://3.bp.blogspot.com.example.org/movie");
        assert !BelgeselPages.mediaUrl("https://example.org/?url=https://3.bp.blogspot.com/movie");
    }
}
