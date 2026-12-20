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
