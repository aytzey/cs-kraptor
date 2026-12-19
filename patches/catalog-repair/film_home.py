"""Restore native catalog and playback methods from the published plugins."""
from pathlib import Path
import json
import runpy
import re
import shutil
import sys
import tempfile
import zipfile

from build import HERE, build, compile_helper, replace

BASE = "051b1f48c70ed5104f1aabd64d070dcfbaba5c01"

def native(smali):
    package = smali / "com/kraptor"
    adapter = "Lcom/kraptor/BackupAdapter;"
    provider, = [p for p in smali.glob("com/*/*.smali")
                 if ".method public linksOriginal(" in p.read_text()]
    plugin = provider.with_name(provider.stem + "Plugin.smali")
    replace(plugin, [("    invoke-static {p1}, Lcom/kraptor/MovieBackup;->setup(Landroid/content/Context;)V", "")])
    text = provider.read_text()
    methods = re.findall(r"(?ms)^\.method public [^\n]+\n(?:(?!^\.end method).)*?^\.end method", text)
    wrappers = [m for m in methods if adapter in m]
    assert len(wrappers) == 4, provider
    for wrapper in wrappers:
        text = text.replace(wrapper, "")
    text, count = re.subn(r"    invoke-static/range \{[vp]\d+ \.\. [vp]\d+\}, Lcom/kraptor/MovieBackup;->remember\(Ljava/lang/Object;\)Ljava/lang/Object;\s+move-result-object [vp]\d+\n", "", text)
    assert count and "MovieBackup;" not in text and adapter not in text
    provider.write_text(text)
    for method, old in (("getMainPage","homeOriginal"), ("load","loadOriginal"),
                        ("loadLinks","linksOriginal"), ("search","searchOriginal")):
        replace(provider, [(".method public " + old + "(", ".method public " + method + "(")])
        continuation = provider.with_name(provider.stem + "$" + method + "$1.smali")
        replace(continuation, [("->" + old + "(", "->" + method + "(", 2)])
    for prefix in ("MovieBackup", "BackupAdapter"):
        for path in package.glob(prefix + "*.smali"):
            path.unlink()
    for prefix in ("MovieBackup", "BackupAdapter"):
        assert not any("Lcom/kraptor/" + prefix in p.read_text() for p in smali.rglob("*.smali"))


def hdf(smali):
    peer = smali / "com/kraptor/PeerPlayback.smali"
    source = peer.read_text()
    # Retain the original 403 prompt. Old cross-provider episode data must never dispatch.
    for name, body in [("links", """    sget-object v0, Ljava/lang/Boolean;->FALSE:Ljava/lang/Boolean;
    return-object v0"""), ("blocked", """    sget-object v0, Lcom/kraptor/NativeSearch;->INSTANCE:Lcom/kraptor/NativeSearch;
    invoke-virtual {p0}, Lcom/lagradost/cloudstream3/MainAPI;->getMainUrl()Ljava/lang/String;
    move-result-object v1
    const/4 v2, 0x0
    invoke-virtual {v0, v1, v2}, Lcom/kraptor/NativeSearch;->unavailable(Ljava/lang/String;Lcom/kraptor/NativeSearch$Suggestion;)Lcom/lagradost/cloudstream3/ErrorLoadingException;
    move-result-object v0
    throw v0""")]:
        start = source.index("\n", source.index(".method public static final " + name + "("))
        end = source.index(".end method", start)
        source = source[:start] + "\n    .locals 3\n" + body + "\n" + source[end:]
    assert "getApiFromNameNull" not in source
    peer.write_text(source)


def update(smali):
    compile_solver = runpy.run_path(str(HERE.parent / "cf-route/build.py"))["solver_smali"]
    with tempfile.TemporaryDirectory() as work:
        compiled = compile_solver(Path(work))
        package = smali / "com/kraptor"
        for prefix in ("CfSolver", "HdfPlayer"):
            for old in package.glob(prefix + "*.smali"):
                old.unlink()
            for new in compiled.glob(prefix + "*.smali"):
                shutil.copyfile(new, package / new.name)
        assert (package / "CfSolver$Lane.smali").is_file()
    compile_helper(smali, "FilmPages")
    anchor = "    sget-object v14, Lcom/kraptor/CfSolver;->PACED:Lokhttp3/Interceptor;"
    target = smali / "com/byayzen/FilmMakinesi.smali"
    source = target.read_text()
    start = source.index(anchor, source.index(".method public linksOriginal("))
    assert source.index("    :cond_167", start) < source.index(".end method", start)
    branch = """    invoke-static {v4}, Lcom/kraptor/FilmPages;->players(Ljava/lang/String;)Lorg/jsoup/nodes/Document;
    move-result-object v8
    if-eqz v8, :old_request
    move-object/from16 v4, v17
    move-object/from16 v7, p1
    move-object/from16 v6, p3
    move-object/from16 v5, p4
    move/from16 v3, p2
    goto :parse_players
    :old_request
"""
    target.write_text(source[:start] + branch + source[start:])
    parts = '    const-string v9, "div.video-parts"'
    title = '    const-string v3, "div.content h1.title"'
    save = "    invoke-static {v10, v11}, Lcom/kraptor/FilmPages;->remember(Ljava/lang/String;Lorg/jsoup/nodes/Document;)V\n"
    replace(target, [(parts, "    :parse_players\n" + parts), (title, save + title)])
    native(smali)


def movie_catalog(output):
    path = output / "plugins.json"
    catalog = json.loads(path.read_text())
    suffix = " Kaynak açılamazsa eşleşen film için HDFilmCehennemi yedeğini kullanır."
    for item in catalog:
        if item["internalName"] in ("FilmModu", "FilmMakinesi", "HDFilmizle", "UgurFilm"):
            item["description"] = item["description"].removesuffix(suffix)
    # The publisher announced the closure at https://t.me/ugurfilm/2257.
    ugur, = [item for item in catalog if item["internalName"] == "UgurFilm"]
    ugur.update(status=0, description="Uğur Film 17 Haziran 2026'da kapandı.")
    path.write_text(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n")


if __name__ == "__main__":
    output = Path(sys.argv[1]).resolve()
    changes = [("FilmMakinesi", 80, update), ("HDFilmCehennemi", 111, hdf),
               ("FilmModu", 46, native), ("HDFilmizle", 30, native), ("UgurFilm", 40, native)]
    build(output, BASE, changes)
    movie_catalog(output)
    for name, _, _ in changes:
        with zipfile.ZipFile(output / (name + ".cs3")) as archive:
            dex = archive.read("classes.dex")
            for symbol in (b"Lcom/kraptor/BackupAdapter;", b"Lcom/kraptor/MovieBackup;", b"getApiFromNameNull"):
                assert symbol not in dex, (name, symbol)
