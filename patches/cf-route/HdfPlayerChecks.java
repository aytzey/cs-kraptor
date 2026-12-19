package com.kraptor;

public final class HdfPlayerChecks {
    public static void main(String[] args) {
        CfSolver.Lane lane = new CfSolver.Lane();
        assert lane.reserve(0, false) == 0;
        assert lane.reserve(500, false) == 500;
        for (int i = 1; i < 5; i++) assert lane.reserve(i * 1000, false) == 0;
        lane.waitingUsers++;
        assert lane.reserve(5000, false) > 0;
        for (int i = 5; i < 10; i++) assert lane.reserve(i * 1000, true) == 0;
        assert lane.reserve(10000, true) == 50000;
        assert lane.reserve(60000, true) == 0;
        assert lane.reserve(60001, true) == 999;
        String site = "https://www.hdfilmcehennemi.ws/";
        String player = "https://hdfilmcehennemi.mobi/video/embed/abc/";
        assert HdfPlayer.isCloseRedirect(site + "__hdc/c/abc/", site);
        assert !HdfPlayer.isCloseRedirect(site + "__hdc/r/abc/", site);
        assert !HdfPlayer.isCloseRedirect("https://other.invalid/__hdc/c/abc/", site);
        assert !HdfPlayer.isCloseRedirect(player, site);
        assert HdfPlayer.isClose(player, "hdfilmcehennemi.mobi");
        assert !HdfPlayer.isClose(player.replace(".mobi/", ".mobi.evil/"), "hdfilmcehennemi.mobi");
        assert !HdfPlayer.isClose(player.replace("https:", "http:"), "hdfilmcehennemi.mobi");
        assert HdfPlayer.isClose("https://closeload.filmmakinesi.to/video/embed/abc/", "closeload.filmmakinesi.to");
        assert !HdfPlayer.isClose(player, "closeload.filmmakinesi.to");
    }
}
