"""Make FilmMakinesi verification an explicit action on the CloudStream home error panel."""
from pathlib import Path
import runpy
import sys
import zipfile

from build import HERE, build, compile_helper, replace

BASE = "2aa30dbfeea63e479998c1e8391ae41db40376ee"


def update(smali):
    work = smali.parent
    runpy.run_path(str(HERE.parent / "cf-route/build.py"))["solver_smali"](work)
    compile_helper(smali, "FilmHome", work / "solver-classes")
    provider = smali / "com/byayzen/FilmMakinesi.smali"
    error = "    :cond_149\n    new-instance v0, Lcom/lagradost/cloudstream3/ErrorLoadingException;"
    replace(provider, [
        ("Lcom/kraptor/CfSolver;->PACED_HOME:", "Lcom/kraptor/FilmHome;->HOME:"),
        ("v16, Lcom/kraptor/CfSolver;->PACED:", "v16, Lcom/kraptor/FilmHome;->PREVIEW:", 2),
        (error, """    :cond_149
    invoke-virtual {v5}, Lcom/lagradost/nicehttp/NiceResponse;->getOkhttpResponse()Lokhttp3/Response;
    move-result-object v0
    invoke-static {v0, v2}, Lcom/kraptor/FilmHome;->error(Lokhttp3/Response;Ljava/lang/String;)Ljava/lang/String;
    move-result-object v2
    new-instance v0, Lcom/lagradost/cloudstream3/ErrorLoadingException;""")
    ])
    source = provider.read_text()
    source = source.replace("CfSolver;->PACED:", "FilmHome;->PREVIEW:", 1)
    # Automatic loads must never invoke the full-screen solver. Keep Play intact.
    before, links = source.split(".method public loadLinks(")
    assert "CfSolver;" not in before and before.count("FilmHome;->PREVIEW:") == 1
    assert links.count("CfSolver;->PACED:") == source.count("CfSolver;->PACED:") == 1
    assert links.count("FilmHome;->PREVIEW:") == 2
    provider.write_text(source)


if __name__ == "__main__":
    output = Path(sys.argv[1]).resolve()
    build(output, BASE, [("FilmMakinesi", 82, update)])
    with zipfile.ZipFile(output / "FilmMakinesi.cs3") as archive:
        dex = archive.read("classes.dex")
        assert b"Lcom/kraptor/FilmPlayer;" in dex and b"Lcom/kraptor/FilmHome;" in dex
        assert not any(s in dex for s in (b"BackupAdapter", b"MovieBackup", b"getApiFromNameNull"))
