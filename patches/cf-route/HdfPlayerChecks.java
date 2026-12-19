package com.kraptor;

public final class HdfPlayerChecks {
    public static void main(String[] args) {
        String site = "https://www.hdfilmcehennemi.ws/";
        String player = "https://hdfilmcehennemi.mobi/video/embed/abc/";
        assert HdfPlayer.isCloseRedirect(site + "__hdc/c/abc/", site);
        assert !HdfPlayer.isCloseRedirect(site + "__hdc/r/abc/", site);
        assert !HdfPlayer.isCloseRedirect("https://other.invalid/__hdc/c/abc/", site);
        assert !HdfPlayer.isCloseRedirect(player, site);
        assert HdfPlayer.isClose(player, "hdfilmcehennemi.mobi");
        assert !HdfPlayer.isClose(player.replace(".mobi/", ".mobi.evil/"), "hdfilmcehennemi.mobi");
        assert !HdfPlayer.isClose(player.replace("https:", "http:"), "hdfilmcehennemi.mobi");
        assert player.equals(HdfPlayer.mirror("https://closeload.filmmakinesi.to/video/embed/abc/"));
    }
}
