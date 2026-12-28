"""Rebuild HDFilmCehennemi so it verifies by itself and always uses its own RapidRame extractor."""
from pathlib import Path
import runpy
import shutil
import sys

from build import HERE, build, compile_helper, replace

BASE = "46687bb91f8a302e4ffcfa5441b80a4cd581a98e"

# The site renumbers its category pages; the old names answer 404 and leave the home row empty.
ROWS = {
    "categories/nette-ilk-filmler": "categories/nette-ilk-filmler-4",
    "categories/tavsiye-filmler-izle3": "categories/tavsiye-filmler-izle2",
    "genres/aile-filmleri-izleyin-7": "genres/aile-filmleri-izleyin-11",
    "genres/aksiyon-filmleri-izleyin-8": "genres/aksiyon-filmleri-izleyin-9",
    "genres/dram-filmlerini-izle-2": "genres/dram-filmlerini-izle-4",
    "genres/fantastik-filmlerini-izleyin-3": "genres/fantastik-filmlerini-izleyin-10",
    "genres/gerilim-filmlerini-izle-4": "genres/gerilim-filmlerini-izle-5",
    "genres/gizem-filmleri-izle-3": "genres/gizem-filmleri-izle-10",
    "genres/komedi-filmlerini-izleyin-2": "genres/komedi-filmlerini-izleyin-3",
    "genres/korku-filmlerini-izle-6": "genres/korku-filmlerini-izle-12",
    "genres/macera-filmlerini-izleyin-5": "genres/macera-filmlerini-izleyin-6",
    "genres/romantik-filmleri-izle-3": "genres/romantik-filmleri-izle-5",
    "genres/savas-filmleri-izle-5": "genres/savas-filmleri-izle-6",
}


def update(smali):
    package = smali / "com/kraptor"
    # getInterceptor() creates a CloudflareKiller, whose constructor wipes every WebView cookie: the first Play
    # threw away the clearance the detail page had just earned, and FilmMakinesi's too.
    wiping = ("    invoke-direct/range {p0 .. p0}, Lcom/kraptor/HDFilmCehennemi;->getInterceptor()"
              "Lcom/kraptor/HDFilmCehennemi$CloudflareInterceptor;\n\n    move-result-object ")
    solver = ", Lcom/kraptor/CfSolver;->INTERCEPTOR:Lokhttp3/Interceptor;"
    replace(package / "HDFilmCehennemi.smali",
            [(f'"{old}"', f'"{new}"') for old, new in ROWS.items()]
            + [(wiping + register, "    sget-object " + register + solver) for register in ("v14", "v46")])
    assert (package / "HdFilmCehennemiRapid.smali").is_file()
    provider = (package / "HDFilmCehennemi.smali").read_text()
    assert provider.count("Lcom/kraptor/HdfPlayer;->load(") == 1
    assert "->getInterceptor()" not in provider
    work = smali.parent
    classes = runpy.run_path(str(HERE.parent / "cf-route/build.py"))["solver_smali"](work)
    assert not (classes / "HdFilmCehennemiRapid.smali").exists()  # the compile-only stub must not replace the real one
    for prefix in ("CfSolver", "HdfPlayer", "FilmHome"):
        for old in package.glob(prefix + "*.smali"):
            old.unlink()
        for new in classes.glob(prefix + "*.smali"):
            shutil.copyfile(new, package / new.name)
    compile_helper(smali, "FilmHome", work / "solver-classes")
    assert "HdFilmCehennemiRapid;->getUrl(" in (package / "HdfPlayer.smali").read_text()
    assert "AlertDialog" not in "".join(f.read_text() for f in package.glob("FilmHome*.smali"))


if __name__ == "__main__":
    build(Path(sys.argv[1]).resolve(), BASE, [("HDFilmCehennemi", 113, update)])
