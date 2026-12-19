"""Update the four published adapters while preserving each provider's current client."""
from pathlib import Path
import sys

from build import build, replace

BASE = "463d058437bf1f1d1ff4c5f7f2111f372612faff"
VERSIONS = {"UgurFilm": 38, "FilmMakinesi": 78, "FilmModu": 44, "HDFilmizle": 28}


def movies(smali):
    root = smali / "com/kraptor"
    domain = ("https://www.hdfilmcehennemi.nl", "https://www.hdfilmcehennemi.ws")
    replace(root / "HdfilmConfig.smali", [(*domain, 2)])
    backup = root / "MovieBackup.smali"
    source = backup.read_text()
    start = source.index("    new-instance v0,", source.index(".method static home("))
    end = source.index("    invoke-static {v0, v1}, Lorg/jsoup/Jsoup;->parse(", start)
    assert "MovieBackup;->text(" in source[start:end]
    replace(backup, [domain, (source[start:end], '''    const-string v0, "/load/page/1/home/"
    invoke-static {v0}, Lcom/kraptor/MovieBackup;->json(Ljava/lang/String;)Lorg/json/JSONObject;
    move-result-object v0
    const-string v1, "html"
    invoke-virtual {v0, v1}, Lorg/json/JSONObject;->getString(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    sget-object v1, Lcom/kraptor/MovieBackup;->origin:Ljava/lang/String;
''')])

    # Only explicitly selected backup cards reach this branch, after sameOrigin and ensureActive.
    details = "    invoke-static {p0, p1}, Lcom/kraptor/MovieBackup;->details("
    replace(root / "BackupAdapter.smali", [(details, '''    sget-object v0, Lcom/lagradost/cloudstream3/APIHolder;->INSTANCE:Lcom/lagradost/cloudstream3/APIHolder;
    const-string v1, "HDFilmCehennemi"
    invoke-virtual {v0, v1}, Lcom/lagradost/cloudstream3/APIHolder;->getApiFromNameNull(Ljava/lang/String;)Lcom/lagradost/cloudstream3/MainAPI;
    move-result-object v0
    if-eqz v0, :standalone
    if-eq v0, p0, :standalone
    invoke-virtual {v0}, Lcom/lagradost/cloudstream3/MainAPI;->getMainUrl()Ljava/lang/String;
    move-result-object v1
    invoke-static {v1}, Lcom/kraptor/MovieBackup;->sameOrigin(Ljava/lang/String;)Z
    move-result v1
    if-eqz v1, :standalone
    invoke-virtual {v0, p1, p2}, Lcom/lagradost/cloudstream3/MainAPI;->load(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
    move-result-object v0
    return-object v0
    :standalone
''' + details)])


if __name__ == "__main__":
    build(Path(sys.argv[1]).resolve(), BASE, [(name, version, movies) for name, version in VERSIONS.items()])
