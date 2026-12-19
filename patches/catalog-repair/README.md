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
and UgurFilm 41. Use this builder for the current release. The older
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

FilmMakinesi's Model Citizen returned an empty player URL and only a
YouTube trailer. In a separate Android diagnostic, the site's player
frame returned HTTP 403. Discard that experimental renderer. The release
keeps native links and reuses the selected detail for one minute. Menu
loading and film playback are independent checks. UgurFilm reset the
connection. Neither failure should trigger a search on another provider.
