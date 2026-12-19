"""Refresh shared movie backup code while preserving each published HTTP client."""
from pathlib import Path
import runpy
import shutil
import sys
import tempfile

from build import HERE, build, run

BASE = "84cd144ce45429db344b3001c5ae32b619b44861"
VERSIONS = {"FilmMakinesi": 79, "FilmModu": 45, "HDFilmizle": 29, "UgurFilm": 39}


def client(source):
    start = source.index(".method private static declared-synchronized client()")
    return source[start:source.index(".end method", start)]


def refresh(smali):
    root = smali / "com/kraptor"
    backup = root / "MovieBackup.smali"
    original = client(backup.read_text())
    for prefix in ("MovieBackup", "BackupAdapter"):
        for old in root.glob(prefix + "*.smali"):
            old.unlink()
        for new in helpers.glob(prefix + "*.smali"):
            shutil.copyfile(new, root / new.name)
    source = backup.read_text()
    backup.write_text(source.replace(client(source), original))
    assert "->loadLinks(" in (root / "BackupAdapter$5.smali").read_text()


if __name__ == "__main__":
    output = Path(sys.argv[1]).resolve()
    with tempfile.TemporaryDirectory() as temp:
        compiler = runpy.run_path(str(HERE.parent / "movie-backup/build.py"))
        compiler["build"](output, Path(sys.argv[2]).resolve(), helpers_only=True)
        run("baksmali", "d", str(output / "helpers.dex"), "-o", temp)
        helpers = Path(temp) / "com/kraptor"
        build(output, BASE, [(name, version, refresh) for name, version in VERSIONS.items()])
