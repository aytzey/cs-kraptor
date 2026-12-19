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
