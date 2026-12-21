package com.kraptor;

public final class FilmEpisodeChecks {
    public static void main(String[] args) {
        String series = "https://filmmakinesi.to/dizi/ada-ve-maestro-izle-2022/";
        assert (series + "sezon-1/bolum-1/").matches(FilmPlayer.EPISODE);
        assert (series + "sezon-4/bolum-6").matches(FilmPlayer.EPISODE);
        assert (series + "sezon-12/bolum-103/?lang=tr").matches(FilmPlayer.EPISODE);
        assert !series.matches(FilmPlayer.EPISODE);
        assert !(series + "sezon-1/").matches(FilmPlayer.EPISODE);
        assert !(series + "sezon-1/bolum-2/fragman").matches(FilmPlayer.EPISODE);
        assert !"https://example.org/dizi/a/sezon-1/bolum-1/".matches(FilmPlayer.EPISODE);
    }
}
