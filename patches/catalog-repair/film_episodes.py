"""Update FilmMakinesi's dynamic player for episode URLs."""
from pathlib import Path
import runpy
import sys

from build import HERE, build, compile_helper, replace, run, tools

BASE = "41a9baa0c45886a04ab7d2c86af21ba883172887"


def update(smali):
    package = smali / "com/kraptor"
    provider = smali / "com/byayzen/FilmMakinesi.smali"
    assert provider.read_text().count("Lcom/kraptor/FilmPlayer;->render(") == 1
    assert "Lcom/kraptor/FilmPlayer;" in (package / "HdfPlayer$1.smali").read_text()
    # Cached movies skip the suspend point. Episodes need their URL after the page request resumes.
    field = "Lcom/byayzen/FilmMakinesi$loadLinks$1;->L$0:Ljava/lang/Object;"
    spill = f"""    invoke-static {{v7}}, Lkotlin/coroutines/jvm/internal/SpillingKt;->nullOutSpilledVariable(Ljava/lang/Object;)Ljava/lang/Object;

    move-result-object v5

    iput-object v5, v1, {field}"""
    replace(provider, [
        (spill, f"    iput-object v7, v1, {field}"),
        # Only real episode cards have ep-kutu. Apply to both season and episode lists.
        ("div.col-12.col-sm-6.col-md-3", "div.ep-kutu", 2),
    ])
    for old in package.glob("FilmPlayer*.smali"):
        old.unlink()
    work = smali.parent
    runpy.run_path(str(HERE.parent / "cf-route/build.py"))["solver_smali"](work)
    compile_helper(smali, "FilmPlayer", work / "solver-classes")
    classes = work / "classes"
    run("javac", "--release", "8", "-cp", f"{classes}:{tools['ANDROID']}", "-d", str(classes),
        str(HERE / "FilmEpisodeChecks.java"))
    run("java", "-ea", "-cp", str(classes), "com.kraptor.FilmEpisodeChecks")


if __name__ == "__main__":
    build(Path(sys.argv[1]).resolve(), BASE, [("FilmMakinesi", 86, update)])
