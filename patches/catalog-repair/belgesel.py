"""Rebuild BelgeselX from the published v42 catalog."""
from pathlib import Path
import sys

from build import HERE, build, compile_helper, replace, run

BASE = "5e7db3769653f79df66590dfacff9abc2d7fa357"
PAGES = "Lcom/kraptor/BelgeselPages;"
QUALITY = PAGES + "->quality(Ljava/lang/String;)I"


def update(smali):
    compile_helper(smali, "BelgeselPages")
    classes = smali.parent / "classes"
    cp = f"{classes}:{Path(sys.argv[2]).resolve() / 'jsoup.jar'}"
    run("javac", "--release", "8", "-cp", cp, "-d", str(classes), str(HERE / "BelgeselChecks.java"))
    run("java", "-ea", "-cp", cp, "com.kraptor.BelgeselChecks")

    package = smali / "com/byayzen"
    target = package / "BelgeselX.smali"
    src = target.read_text()
    start = src.index("    :cond_3a1\n", src.index(".method public loadLinks("))
    end = src.index("    if-nez v0, :cond_3ff", start)
    assert "Ljava/lang/Character;->isDigit(C)Z" in src[start:end]
    relay = src.index('    .local v8, "fileUrl":Ljava/lang/String;', end)
    direct = src.index("    :cond_865\n", relay)
    assert all(name in src[relay:direct] for name in ('"belgeselx.php"', '"belgeselx2.php"'))
    redirect = src.index("    :try_start_bdd\n", direct)
    log = src.index("    .line 363\n", redirect)
    assert '"profile/picture"' in src[redirect:log]
    replace(target, [
        ("    move-object v7, v5\n\n    move-object/from16 v4, v23",
         f"""    invoke-static {{v5, v13}}, {PAGES}->movieData(Ljava/lang/String;Lorg/jsoup/nodes/Document;)Ljava/lang/String;
    move-result-object v7
    move-object/from16 v4, v23"""),
        (src[start:end], f"""    :cond_3a1
    invoke-static/range {{p1 .. p1}}, {PAGES}->episodeId(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
"""),
        (src[relay:direct], f"""    .local v8, "fileUrl":Ljava/lang/String;
    move/from16 v53, v15
    :try_end_835
    .catch Ljava/lang/Exception; {{:try_start_819 .. :try_end_835}} :catch_f67
    move/from16 v54, v1
    move/from16 v56, v10
    move/from16 v55, v14
    # The relay exception handler reads v10 as a nullable reference.
    const/4 v10, 0x0
    :try_start_83e
    invoke-static {{v8}}, {QUALITY}
    move-result v9
    :try_end_842
    .catch Ljava/lang/Exception; {{:try_start_83e .. :try_end_842}} :catch_f36
    if-nez v9, :cond_ab8
    :try_start_844
"""),
        (src[redirect:log], f"""    :try_start_bdd
    invoke-static {{v0}}, {PAGES}->mediaUrl(Ljava/lang/String;)Z
    move-result v5
    if-eqz v5, :cond_df0
"""),
        (src[src.index("    new-instance v5,", log):src.index("    :try_end_c12", log)],
         '    const-string v5, "BelgeselX video"\n'),
    ])

    callback = package / "BelgeselX$loadLinks$2$1$1.smali"
    src = callback.read_text()
    start = src.index("    check-cast v1, Ljava/lang/CharSequence;", src.index("    .line 372\n"))
    end = src.index("    invoke-virtual {v0, v1}, Lcom/lagradost/cloudstream3/utils/ExtractorLink;->setQuality", start)
    # The final media request leaves the site. Forwarding the page Referer returns HTTP 403.
    replace(callback, [('const-string v1, "https://belgeselx.com/"', 'const-string v1, ""'),
                       (src[start:end], f"""    invoke-static {{v1}}, {QUALITY}
    move-result v1
""")])


if __name__ == "__main__":
    build(Path(sys.argv[1]).resolve(), BASE, [("BelgeselX", 42, update)])
