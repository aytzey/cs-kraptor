"""Rebuild only FilmMakinesi's home and detail panel from version 84."""
from pathlib import Path
import runpy
import sys

from build import HERE, build, compile_helper

BASE = "d509a42beb6d6014ea465b0ff23db15a2718eeb0"


def update(smali):
    provider = (smali / "com/byayzen/FilmMakinesi.smali").read_text()
    for method in ("HOME:", "error(", "detailError("):
        assert provider.count("Lcom/kraptor/FilmHome;->" + method) == 1
    package = smali / "com/kraptor"
    assert (package / "FilmHome.smali").is_file()
    for old in package.glob("FilmHome*.smali"):
        old.unlink()
    work = smali.parent
    runpy.run_path(str(HERE.parent / "cf-route/build.py"))["solver_smali"](work)
    compile_helper(smali, "FilmHome", work / "solver-classes")
    panel = (package / "FilmHome$SitePanel.smali").read_text()
    assert "onDetachedFromWindow()" in panel and "->destroy()V" in panel
    assert "AlertDialog" not in panel


if __name__ == "__main__":
    build(Path(sys.argv[1]).resolve(), BASE, [("FilmMakinesi", 84, update)])
