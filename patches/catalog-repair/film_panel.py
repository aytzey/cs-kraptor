"""Rebuild only FilmMakinesi's home and detail panel from version 88."""
from pathlib import Path
import runpy
import sys

from build import HERE, build, compile_helper

BASE = "7aacca7e26b191c4a22536c0c074e90e6b313cba"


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
    browser = "".join(f.read_text() for f in package.glob("FilmHome*.smali"))
    assert "onPageCommitVisible(" in browser and "onPageFinished(" in browser
    assert "->postDelayed(" in browser and "->getUrl()" in browser
    # Recheck rendered posters locally. Only a busy or failed page may navigate again, through open().
    assert browser.count("->loadUrl(") == 1 and "->reload()" not in browser


if __name__ == "__main__":
    build(Path(sys.argv[1]).resolve(), BASE, [("FilmMakinesi", 88, update)])
