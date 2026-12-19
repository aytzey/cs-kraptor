"""Update FilmMakinesi's dynamic player without changing other providers."""
from pathlib import Path
import runpy
import sys
import zipfile

from build import HERE, build, compile_helper, replace
from film_home import movie_catalog

BASE = "17c1542c45ef235c4a83205a032e987ad8b305ae"


def update(smali):
    work = smali.parent
    runpy.run_path(str(HERE.parent / "cf-route/build.py"))["solver_smali"](work)
    compile_helper(smali, "FilmPlayer", work / "solver-classes")
    anchor = '    const-string v9, "div.video-parts"'
    replace(smali / "com/byayzen/FilmMakinesi.smali", [(anchor, """    invoke-static {v7, v8}, Lcom/kraptor/FilmPlayer;->render(Ljava/lang/String;Lorg/jsoup/nodes/Document;)Lorg/jsoup/nodes/Document;
    move-result-object v8
""" + anchor)])
    # Reuse the same asset client for the Close embed inside this plugin only.
    replace(smali / "com/kraptor/HdfPlayer$1.smali", [
        ("new-instance v1, Landroid/webkit/WebViewClient;", "new-instance v1, Lcom/kraptor/FilmPlayer;"),
        ("Landroid/webkit/WebViewClient;-><init>()V", "Lcom/kraptor/FilmPlayer;-><init>()V"),
    ])


if __name__ == "__main__":
    output = Path(sys.argv[1]).resolve()
    build(output, BASE, [("FilmMakinesi", 81, update)])
    movie_catalog(output)
    with zipfile.ZipFile(output / "FilmMakinesi.cs3") as archive:
        dex = archive.read("classes.dex")
        assert b"Lcom/kraptor/FilmPlayer;" in dex
        assert not any(s in dex for s in (b"BackupAdapter", b"MovieBackup", b"getApiFromNameNull"))
