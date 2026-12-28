"""Keep FilmMakinesi usable while the site is slow or answers some pages with 503."""
from pathlib import Path
import runpy
import sys

from build import HERE, build, compile_helper, replace

BASE = "864e6b92f7b1894ce71169b915c4b651a625d745"


def update(smali):
    package = smali / "com/kraptor"
    for prefix in ("FilmPlayer", "FilmHome"):
        for old in package.glob(prefix + "*.smali"):
            old.unlink()
    work = smali.parent
    runpy.run_path(str(HERE.parent / "cf-route/build.py"))["solver_smali"](work)
    for name in ("FilmPlayer", "FilmHome"):
        compile_helper(smali, name, work / "solver-classes")
    provider = smali / "com/byayzen/FilmMakinesi.smali"
    sequential = "    iput-boolean v0, p0, Lcom/byayzen/FilmMakinesi;->sequentialMainPage:Z"
    # The provider throws in two places: after a refused page (503) and after a failed request (timeout).
    refused = ("    invoke-virtual {v5}, Lcom/lagradost/nicehttp/NiceResponse;->getOkhttpResponse()Lokhttp3/Response;\n\n"
               "    move-result-object v0\n\n    invoke-static {v0, v2}, Lcom/kraptor/FilmHome;->error(")
    source = provider.read_text()
    home = source.index(".method public getMainPage(ILcom/lagradost/cloudstream3/MainPageRequest;")
    start = source.rindex("    new-instance v3, Lcom/lagradost/cloudstream3/ErrorLoadingException;", home, source.index(".end method", home))
    provider.write_text(source[:start] + skip("timeout") + source[start:])
    replace(provider, [
        # Five sections at 15 s each hit CloudStream's 120 s limit. CfSolver still starts them one second apart.
        (sequential, "    const/4 v2, 0x0\n" + sequential.replace("v0", "v2")),
        (refused, skip("refused") + refused),
    ])


def skip(label):
    return f"""    invoke-static {{v1, v10}}, Lcom/kraptor/FilmHome;->optional(Lcom/lagradost/cloudstream3/MainAPI;Lcom/lagradost/cloudstream3/MainPageRequest;)Z
    move-result v0
    if-eqz v0, :first_{label}
    const/4 v0, 0x0
    return-object v0
    :first_{label}
"""

if __name__ == "__main__":
    build(Path(sys.argv[1]).resolve(), BASE, [("FilmMakinesi", 87, update)])
