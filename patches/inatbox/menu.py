"""Rebuild the native InatBox menu and cold search from the same release snapshot."""
import json
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "catalog-repair"))
from build import build, replace

BASE = "4d60ba4d85a2ee5b6567bd8269b6d576f91579ac"
SPORT = "https://sprbox.top/CDN/001/SPR/v2/"
BOX = "https://diziboxen.top/CDN/001/002/dizibox/v2/"
# Native categories from the app's ct.php. Keep sports first in CloudStream.
PAGES = {
    "Spor": SPORT + "spor_v3.php",
    "Derbiler": SPORT + "derbiler.php",
    "Ulusal": BOX + "tv/ulusal.php",
    "Liste 1 - TR": BOX + "tv/list1.php",
    "Liste 2 - GLB": BOX + "tv/list2.php",
    "Sinema": BOX + "tv/sinema.php",
    "Belgesel": BOX + "tv/belgesel.php",
    "Haber": BOX + "tv/haber.php",
    "EBA TV": BOX + "tv/eba.php",
    "Çocuk": BOX + "tv/cocuk.php",
    "Dini": BOX + "tv/dini.php",
    "EXXEN": BOX + "ex/index.php",
    "Gain": BOX + "ga/index.php",
    "Netflix": BOX + "nf/index.php",
    "HBO Max - BLUTV": BOX + "hb/index.php",
    "Disney+": BOX + "dsny/index.php",
    "Amazon Prime": BOX + "amz/index.php",
    "Tabii": BOX + "tbi/index.php",
    "Mubi": BOX + "film/mubi.php",
    "TOD": SPORT + "ccc/a/index.php",
    "Yabancı Diziler": BOX + "yabanci-dizi/index.php",
    "Yerli Diziler": BOX + "yerli-dizi/index.php",
    "Yerli Filmler": BOX + "film/yerli-filmler.php",
}
SEARCH = ("Spor", "Derbiler", "Ulusal", "Netflix", "Yerli Diziler", "Yabancı Diziler", "Yerli Filmler")


def array(values, dest, value, index):
    lines = [f"    const/16 {dest}, {len(values)}", f"    new-array {dest}, {dest}, [Ljava/lang/String;"]
    for n, text in enumerate(values):
        lines.extend([f"    const-string {value}, {json.dumps(text)}",
                      f"    const/16 {index}, {n}",
                      f"    aput-object {value}, {dest}, {index}"])
    return "\n".join(lines) + "\n\n"


def update(smali):
    path = smali / "com/keyiflerolsun/InatBoxBC.smali"
    # CloudStream loads every section on startup. Bursts left the last rows and player returning 520.
    # Keep the provider's coroutine delay under its request mutex, including cold search.
    replace(path, [
        ("    const-wide/16 v24, 0xc8", "    const-wide/16 v24, 1500"),
        ("    const-wide/16 v2, 0x7530", "    const-wide/32 v2, 60000"),
    ])
    source = path.read_text()
    start = source.index("    const/16 v2, 0x12", source.index(".method public constructor <init>()V"))
    end = source.index("    invoke-static {v2}, Lcom/lagradost/cloudstream3/MainAPIKt;->mainPageOf", start)
    assert source[start:end].count("Lkotlin/TuplesKt;->to") == 18
    lines = [f"    const/16 v2, {len(PAGES)}", "    new-array v2, v2, [Lkotlin/Pair;"]
    for n, (name, url) in enumerate(PAGES.items()):
        lines.extend([f"    const-string v0, {json.dumps(url)}",
                      f"    const-string v1, {json.dumps(name)}",
                      "    invoke-static {v0, v1}, Lkotlin/TuplesKt;->to(Ljava/lang/Object;Ljava/lang/Object;)Lkotlin/Pair;",
                      "    move-result-object v0",
                      f"    const/16 v1, {n}",
                      "    aput-object v0, v2, v1"])
    source = source[:start] + "\n".join(lines) + "\n\n" + source[end:]

    start = source.index('    const-string v23, "Sinema Kanallar')
    end = source.index("    invoke-static {v4}, Lkotlin/collections/CollectionsKt;->listOf", start)
    live = [name for name, url in PAGES.items() if name == "Spor" or "/tv/" in url]
    source = source[:start] + array(live, "v4", "v19", "v20") + source[end:]
    start = source.index('    const-string v14, "https://diziboxen.help/', source.index(".method public search("))
    end = source.index("    invoke-static {v8}, Lkotlin/collections/CollectionsKt;->listOf", start)
    assert source[start:end].count("https://") == 6
    source = source[:start] + array([PAGES[name] for name in SEARCH], "v8", "v9", "v10") + source[end:]
    assert "sprboxs.bar" not in source and "diziboxen.help" not in source
    assert len(set(PAGES.values())) == len(PAGES)
    path.write_text(source)


if __name__ == "__main__":
    build(Path(sys.argv[1]).resolve(), BASE, [("InatBox", 60, update)])
