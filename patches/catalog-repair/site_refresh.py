"""Rebuild the two independent movie providers from their published packages."""
from pathlib import Path
import runpy
import shutil
import sys
import zipfile

from build import HERE, build, compile_helper, replace

BASE = "676d868b26b0f9e1966454029d2a71ba65b7f529"
PLAYER = "Lcom/kraptor/HdfPlayer;"
HOME = "Lcom/kraptor/FilmHome;"
RESPONSE = "Lcom/lagradost/nicehttp/NiceResponse;"
ERROR = "Lcom/lagradost/cloudstream3/ErrorLoadingException;"


def update(smali, provider, hdf):
    work = smali.parent
    classes = runpy.run_path(str(HERE.parent / "cf-route/build.py"))["solver_smali"](work)
    package = smali / "com/kraptor"
    for prefix in ("CfSolver", "FilmHome", "HdfPlayer") if hdf else ("CfSolver", "FilmHome"):
        for old in package.glob(prefix + "*.smali"):
            old.unlink()
        for new in classes.glob(prefix + "*.smali"):
            shutil.copyfile(new, package / new.name)
    compile_helper(smali, "FilmHome", work / "solver-classes")
    target = smali / ("com/" + provider + ".smali")
    store = f"    iput-object v0, p0, Lcom/{provider};->mainUrl:Ljava/lang/String;"
    setter = PLAYER + "->configure" if hdf else HOME + "->origin"
    replace(target, [(store, f"""    invoke-static {{v0}}, {setter}(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
{store}""")])

    # Insert after coroutine resumption, before parsing a blocked response as a film.
    src, tmp = ("v11", "v12") if hdf else ("v3", "v11")
    detail = f"    check-cast {src}, {RESPONSE}"
    text = target.read_text()
    start = text.index(".method public load(")
    end = text.index(".end method", start)
    assert text[start:end].count(detail) == 1
    guard = f"""
    invoke-virtual {{{src}}}, {RESPONSE}->getOkhttpResponse()Lokhttp3/Response;
    move-result-object {tmp}
    invoke-static {{{tmp}}}, {HOME}->detailError(Lokhttp3/Response;)Ljava/lang/String;
    move-result-object {tmp}
    if-eqz {tmp}, :read_movie
    new-instance v0, {ERROR}
    invoke-direct {{v0, {tmp}}}, {ERROR}-><init>(Ljava/lang/String;)V
    throw v0
    :read_movie
"""
    target.write_text(text[:start] + text[start:end].replace(detail, detail + guard) + text[end:])
    return target


def hdfilm(smali):
    target = update(smali, "kraptor/HDFilmCehennemi", True)
    package = target.parent
    redirect = f"""    invoke-static/range {{p1 .. p1}}, {PLAYER}->currentUrl(Ljava/lang/String;)Ljava/lang/String;
    move-result-object p1
"""
    text = target.read_text()
    for method in ("load", "loadLinks"):
        pos = text.index("    .end annotation\n\n", text.index(".annotation build Lorg/jetbrains/annotations/Nullable;",
                         text.index(".method public " + method + "("))) + len("    .end annotation\n\n")
        text = text[:pos] + redirect + text[pos:]
    # CloudStream calls load() for automatic previews as well as selected movies.
    auto = """    invoke-direct/range {p0 .. p0}, Lcom/kraptor/HDFilmCehennemi;->getInterceptor()Lcom/kraptor/HDFilmCehennemi$CloudflareInterceptor;

    move-result-object v14"""
    assert text.index(".method public load(") < text.index(auto) < text.index(".method public loadLinks(")
    text = text.replace(auto, "    sget-object v14, " + HOME + "->SESSION:Lokhttp3/Interceptor;", 1)
    target.write_text(text)
    replace(target, [
        ("    const/16 v19, 0xff8", f"""    sget-object v15, {HOME}->SESSION:Lokhttp3/Interceptor;
    const/16 v19, 0xdf8"""),
        ("    :try_start_19b\n", f"""    :try_start_19b
    invoke-virtual {{v5}}, {RESPONSE}->getOkhttpResponse()Lokhttp3/Response;
    move-result-object v8
    invoke-static {{v8, v7}}, {HOME}->error(Lokhttp3/Response;Ljava/lang/String;)Ljava/lang/String;
    move-result-object v7
""")])
    config = package / "HdfilmConfig.smali"
    text = config.read_text()
    start = text.index("\n", text.index(".method public static origin("))
    end = text.index(".end method", start)
    config.write_text(text[:start] + f"""
    .locals 1
    invoke-static {{}}, {PLAYER}->origin()Ljava/lang/String;
    move-result-object v0
    return-object v0
""" + text[end:])
    replace(package / "HDFilmCehennemiExtractor$getUrl$2.smali", [
        ('    const-string v6, "https://www.hdfilmcehennemi.nl/"',
         f"    invoke-static {{}}, {PLAYER}->referer()Ljava/lang/String;\n    move-result-object v6")])


def makinesi(smali):
    update(smali, "byayzen/FilmMakinesi", False)
    assert "Lcom/kraptor/FilmPlayer;" in (smali / "com/kraptor/HdfPlayer$1.smali").read_text()


if __name__ == "__main__":
    output = Path(sys.argv[1]).resolve()
    changes = [("HDFilmCehennemi", 112, hdfilm), ("FilmMakinesi", 83, makinesi)]
    build(output, BASE, changes)
    for name, _, _ in changes:
        with zipfile.ZipFile(output / (name + ".cs3")) as archive:
            dex = archive.read("classes.dex")
            assert b"detailError" in dex
            assert not any(s in dex for s in (b"BackupAdapter", b"MovieBackup", b"getApiFromNameNull"))
            if name == "HDFilmCehennemi":
                assert b"hdfilmcehennemi.ws" not in dex and b"hdfilmcehennemi.nl" not in dex
