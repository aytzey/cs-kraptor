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
        CfSolver.Lane startup = new CfSolver.Lane();
        assert startup.reserve(0, false) == 0;
        startup.challenged(0);
        assert startup.reserve(500, false) == 500;
        for (int i = 1; i <= 10; i++) assert startup.reserve(i * 1000, i > 5) == 0;
        assert startup.reserve(11000, true) == 50000;
        String site = "https://www.hdfilmcehennemi.ws/";
        String player = "https://hdfilmcehennemi.mobi/video/embed/abc/";
        String live = "https://www.hdfilmcehennemi.is";
        assert HdfPlayer.configure("").equals(live);
        assert HdfPlayer.configure(site).equals(live);
        assert HdfPlayer.configure(site.replace(".ws", ".nl")).equals(live);
        assert HdfPlayer.configure("https://www.hdfilmcehennemi.is.evil.test").equals(live);
        assert HdfPlayer.currentUrl(site + "title/?x=2").equals(live + "/title/?x=2");
        assert HdfPlayer.currentUrl(player).equals(player);
        assert HdfPlayer.currentUrl(null) == null;
        String moved = "https://www.hdfilmcehennemi.example/";
        assert HdfPlayer.configure(moved).equals(moved.substring(0, moved.length()-1));
        assert HdfPlayer.currentUrl(live + "/title/").equals(moved + "title/");
        assert HdfPlayer.referer().equals(moved);
        assert HdfPlayer.configure(null).equals(live);
        assert HdfPlayer.isSite(live + "/__hdc/r/abc/");
        assert !HdfPlayer.isSite(live + ".evil.test/__hdc/r/abc/");
        assert !HdfPlayer.isSite(player);
        assert !HdfPlayer.isSite(null);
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
