# DiziMom 64 and Turkdizileri 35

Rebuild from the repository root with the Android, smali and Java tools
used by `../series-playback/build.py`. The second argument contains
`jsoup.jar` and `okhttp.jar`. Their digests are checked before compilation.

```sh
python3 patches/catalog-repair/build.py /tmp/catalog-build /path/to/jars
cmp DiziMom.cs3 /tmp/catalog-build/DiziMom.cs3
cmp Turkdizileri.cs3 /tmp/catalog-build/Turkdizileri.cs3
```

The builder reads the pinned Git revision and checks the expected bytecode
sites, manifest versions and catalog versions. It replaces only these two
packages. For a later release, rebase the inputs before copying plugins.json.

## Android 15 emulator checks with CloudStream 4.9.1

* DiziMom returned 25 recent episodes. Resolve a card's series on selection.
  Resolving every card took about 30 seconds. Verify both an episode card
  and a search for Breaking Bad lead to the series. Only video.twimg.com
  needs the final Referer cleared. Other players depend on installed extractors.
* Show TV returned 12 programs. Search for Aşk and open Kızılcık Şerbeti.
* TV8 returned 30 competition shows. Search for MasterChef Türkiye and
  select a video. Fetch its current playlist when starting playback.

For each example, check the HLS playlist and first media segment. Show TV
and TV8 list the videos visible on the program page. Older archive pages
and every alternate host were outside these checks.

## Native movie providers

Run `python3 patches/catalog-repair/film_home.py /tmp/movies /path/to/jars`
to build HDFilmCehennemi 112, FilmMakinesi 81, FilmModu 47, HDFilmizle 31
and UgurFilm 41. For FilmMakinesi 82, use the command below. The older
movie-backup and hdf-detail builders contain cross-provider paths.

Keep every lookup and player on the selected provider. The builder restores
the four providers' original coroutine entry points, removes their backup
adapters and prevents HDFilmCehennemi from looking up a peer after a 403.
Old peer episode identifiers fail closed. Never infer provider success
from a different extension playing the same title.

Test in CloudStream with only one plugin installed. Open Yeni Eklenen
Filmler in HDFilmCehennemi and select the first poster. Akbaba Kahramanlar
Efsanesi played through RapidRame at 1920×1080 for 10 seconds on Android 15.
FilmMakinesi requests five sections and CloudStream automatically loads
three previews. Check the first detail and Play after a cold launch.
Measure until posters appear and then until playback advances. Repeated
selections within a minute can still queue.

### FilmMakinesi 82

Run `python3 patches/catalog-repair/film_player.py /tmp/player /path/to/jars`
from the repository root. The builder reads the published version 81,
checks both call sites, and replaces only FilmMakinesi in the catalog.

When the player iframe is empty, navigate to the selected film in WebView.
Replaying cached markup with loadDataWithBaseURL left the player empty
even when the frame returned HTTP 200. Read the live player and tabs once
the page fills them. A trailer link is outside the player. Both the movie
page and the Close embed need the provider's HTTP client for template
scripts because WebView received HTML for jQuery.

Check with only FilmMakinesi installed. Model Citizen played in Close at
1920×1080 and resumed past minute 26 of 93. Akbaba Kahramanlar Efsanesi
played through the site's RapidRame for 15 seconds. Check the duration
and playback position to catch sample clips and empty streams.

Uğur Film [announced its closure](https://t.me/ugurfilm/2257) on June 17,
2026. Keep its catalog status at 0 unless the publisher resumes service.
The catalog drops the obsolete backup descriptions for all four plugins.

### FilmMakinesi 83

Run `python3 patches/catalog-repair/film_start.py /tmp/film-start /path/to/jars`
from the repository root. Only FilmMakinesi changes. CloudStream can call
both `load` and `search` without a click. Keep those calls and the five home
sections free of dialogs. Only the FilmMakinesi home error offers verification.
Keep the original player path for an explicit Play action.

On a fresh emulator, select FilmMakinesi as home. If the site asks for
verification, check the button with the D-pad, press Back, then restart.
No WebView should open by itself. Press the button again and check that
Son Filmler loads once the site shows its catalog. Open the first film and
check that playback advances. Repeat after a restart with a valid session.
Recheck the home error panel and reload button IDs after CloudStream UI updates.

### HDFilmCehennemi 113 and FilmMakinesi 84

Run `python3 patches/catalog-repair/site_refresh.py /tmp/sites /path/to/jars`.
The HDFilmCehennemi provider, Close and RapidRame must agree on the
catalog domain. Check saved movie URLs from .nl and .ws after a move.
The native first row uses `/load/page/1/home/` with the provider headers
and returns JSON containing HTML. A plain browser navigation returns 404.

Install both plugins together. With no site session, open a movie from
search or history and verify that a challenge produces a button on the
movie screen. Check Back and retry with the D-pad. On FilmMakinesi, open
the first movie immediately after verification. The first rejected home
request used to consume the last slot needed to start the player.
Keep HTTP 429 separate from verification and respect the site's limits.

### HDFilmCehennemi 114

Run `python3 patches/catalog-repair/hdf_auto.py /tmp/hdf-auto /path/to/jars`.
Version 113 passed every emulator check and still failed on the TV, because
the emulator only had one or two plugins installed. Test movie players with
the full catalog installed.

* KraptorPlus also registers an extractor for the HDFilmCehennemi host. It is
  an older copy without the challenge solver. Plugins load in parallel and
  `loadExtractor` takes the last registration, so the winner changes on every
  app start. When KraptorPlus won, RapidRame waited 23 to 36 seconds and the
  clearance expired before the next source. `HdfPlayer` now calls the plugin's
  own RapidRame extractor. In logcat, compare the order of the two
  `Adding HDFilmCehennemi (https://www.` ExtractorApi lines.
* CloudStream's `CloudflareKiller` constructor calls `removeAllCookies`.
  `loadLinks` created one on the first Play after each app start, which threw
  away the clearance the detail page had just earned, and FilmMakinesi's. It
  now uses `CfSolver.INTERCEPTOR`. Nine other plugins still create one.
* A challenged detail page now opens the inline panel from FilmMakinesi 85 in
  place of a button. A successful solve no longer blocks the next one for a
  minute, and a failed one blocks for one minute, not ten.
* The site renumbers its category pages. 13 home rows answered 404. Current
  names are in the `/tur/` and `/category/` links of the home page; the
  `/load/page/1/` paths use `genres/` and `categories/` with the same names.

Z1Mini, CloudStream 4.9.1, full catalog, KraptorPlus registered last: the
detail page opened without a key press and RapidRame resolved in one second.
The first Play after an app start took 13 s without a new challenge, against
47 s and a verification button on 113. Screenshots of the player are black on
this box; check frame times with `dumpsys SurfaceFlinger --latency`.

### FilmMakinesi 89

Run `python3 patches/catalog-repair/film_panel.py /tmp/film-panel /path/to/jars`.
The verification panel looked for posters five times and then stopped. When
the overloaded site answered that page with a plain 503, version 88 stayed on
"503 Service Unavailable" until the viewer pressed reload. The panel now opens
the site again five seconds after a 503 or a failed load. Delayed posters
still never cause a second navigation.

A box that already holds a clearance rarely opens this panel, so test on a
fresh profile. On an Android 11 emulator with the full catalog and two forced
503 answers, 88 never left the page and 89 showed the home after 26 s.
Without forced errors a wiped profile took 20 s and the first film played.

### FilmMakinesi 88

Run `python3 patches/catalog-repair/film_slow.py /tmp/film-slow /path/to/jars`.
On December 29 the site took 15 to 18 s per page and answered some with a
plain 503, which is not a Cloudflare challenge. Version 87 failed in two ways:

* CloudStream drops the whole home when one section throws. One 503 on the
  third section hid two loaded ones behind "Siteye ulaşılamıyor". Now only
  the first section can fail the home, and the sections load together,
  started one second apart by `CfSolver`.
* `FilmPlayer` gave the live page 10 s to fill the player, then reported
  "Bağlantı bulunamadı". It now waits up to 40 s and still returns as soon
  as the links appear.

A page refused with a plain 503 is requested once more, and the player page
is loaded again. Look for `busy` under the `KraptorCf` log tag.

Z1Mini, full catalog, site still slow: without the retry 7 of 9 titles
played, with it 10 of 10 (8 busy answers). Home took 50 to 69 s after an app
start and playback began 19 to 34 s after Play. Test while the site is slow.

### FilmMakinesi 87

Run `python3 patches/catalog-repair/film_episodes.py /tmp/film-episodes /path/to/jars`.
The build checks the episode URL pattern and patches both episode selectors.
Only count `.ep-kutu` cards. The layout classes also matched an extra 948th
episode in Ada ve Maestro season 1.

Test an uncached episode. A cached movie skips the request that used to clear
the selected URL before the player could load the page. Version 86 returned
No Links Found for Ada ve Maestro S1E1. Check S1E1 and S4E6 for playback
progress. For Tulsa King S1E1 the site shows a removal notice and leaves a
trailer iframe. Show the notice and skip the trailer.

On Android 11 with CloudStream 4.9.1 in TV mode, both episodes resumed
and advanced, at 960×480 and 852×480. Mouse also played. An auxiliary
SingleSampleMediaPeriod request returned HTTP 403 during playback.

### FilmMakinesi 86

Run the version 89 command at commit `41a9baa`.
Version 86 checks for posters as soon as the page becomes visible.
If they are missing when loading finishes, it checks the same document
up to five more times at one-second intervals. A new navigation invalidates
pending checks. Test with delayed posters and with the panel closed while
waiting. Neither case should issue another browser navigation.

On the Android 11 emulator with WebView 160 and CloudStream 4.9.1,
Son Filmler loaded twice with fresh browser profiles and once after
restarting the app. A direct Mouse link opened in another fresh profile.
All four runs completed without pressing a verification button.
Playback resumed at 1792×1080 and advanced from 17 to 26 seconds.
An auxiliary media request returned HTTP 403 during playback.

### FilmMakinesi 85

For the original panel build, use the same command at commit `e851275`.
Only the FilmMakinesi package changes. The visible home or detail panel
opens the site's own page inline. Once posters appear, CloudStream retries
the original view. The one-minute guard prevents repeated refreshes.
The site can still ask the viewer to interact. Keep the remote usable
for changing providers while the page is open.

Test with only FilmMakinesi installed in CloudStream 4.9.1 TV layout.
On Android 11 with WebView 160, v84 waited for the verification button.
With a fresh browser profile, v85 loaded Son Filmler without a click.
Mouse played at 1792×1080 and advanced from 26 to 35 seconds. Force-stop
and reopen the app to check that the catalog returns. Repeat from a fresh
profile with no home provider and open `/film/mouse-2026/` directly.
Playback resumed and advanced from 40 to 47 seconds.

### BelgeselX 43

Run `python3 patches/catalog-repair/belgesel.py /tmp/belgesel /path/to/jars`.
The build checks episode parsing and quality labels before packaging.

Episode cards pass `href|onclickId` to `loadLinks`. The href may already contain
the same ID in `?bolum=`. Keeping every digit also includes numbers in the
title. Check the first episode of `inside-9-11` (12658) and the first episode
of `hazen-audel-and-daglari-kabile-yasami` (17877). On the latter, check
the site's 1080p relay and confirm the playback position advances.
The relay can redirect to `3.bp.blogspot.com`. Passing the site Referer
to the final media request returned HTTP 403. Without it a range request
returned HTTP 206 and MP4 data. Keep the page headers on site requests.

CloudStream 4.9.1 on the Android 15 emulator played episodes 17877
(1920×1080), 12658 (640×478) and 2034 (1280×720) with only BelgeselX
installed. A successful episode listing alone missed the v42 failure.
