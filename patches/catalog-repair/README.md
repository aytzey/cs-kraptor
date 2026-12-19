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

## Movie backup cards

`python3 patches/catalog-repair/movies.py /tmp/movie-build /path/to/jars`
uses a pinned revision with the current domain defaults. It updates the shared
adapter in UgurFilm, FilmMakinesi, FilmModu and HDFilmizle. Test home and
search with a fresh domain cache. An unavailable catalog should show
21 labeled backup cards from the provider's JSON feed. A search for
Matrix returned five results. Existing original results still take priority.

In CloudStream 4.9.1, install HDFilmCehennemi 111 and UgurFilm 40. Select
Evil Dead Burn under UgurFilm. The backup detail should open under
HDFilmCehennemi and Play Movie should advance on RapidRame. The independent
app_process probe has no registered provider or Activity, so a successful
search there cannot confirm playback. A missing or different-origin provider
keeps the old standalone detail path, which may fail at site verification.
For an original movie with no usable links, the installed provider handles
the unique match after the adapter verifies its identity. FilmMakinesi 80
played Evil Dead Burn for 21 seconds this way. Run BackupChecks and
AdapterChecks from backup-checks.dex with the app and plugin on the Android
classpath. They cover identity mismatches, cancellation, working originals
and suspended detail and player calls.
