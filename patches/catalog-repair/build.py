"""Rebuild the changed providers from the last published catalog."""
import hashlib
import json
from pathlib import Path
import runpy
import subprocess
import sys
import tempfile
import zipfile

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
BASE = "0523303d02b96697fe1c822235ea7369972f84c7"
tools = runpy.run_path(str(HERE.parent / "series-playback/build.py"))
run = tools["run"]


def published(base, name):
    return subprocess.check_output(["git", "-C", REPO, "show", base + ":" + name])


def replace(path, changes):
    source = path.read_text()
    for old, new, *count in changes:
        assert source.count(old) == (count[0] if count else 1), (path, old)
        source = source.replace(old, new)
    path.write_text(source)


def compile_helper(smali, name, *dependencies):
    work = smali.parent
    classes = work / "classes"
    stubs = HERE.parent / "animeler/stubs"
    jars = Path(sys.argv[2]).resolve()
    for file, digest in tools["JARS"].items():
        assert hashlib.sha256((jars / file).read_bytes()).hexdigest() == digest, file
    classpath = ":".join([tools["ANDROID"]] + [str(jars / file) for file in tools["JARS"]] + list(map(str, dependencies)))
    run("javac", "--release", "8", "-nowarn", "-cp", classpath, "-d", str(classes),
        *map(str, (HERE.parent / "movie-backup/stubs").rglob("*.java")),
        *map(str, (HERE.parent / "movie-playback/stubs").rglob("*.java")),
        str(stubs / "kotlin/jvm/functions/Function1.java"),
        str(stubs / "com/lagradost/cloudstream3/utils/ExtractorLinkType.java"),
        str(HERE / (name + ".java")))
    run(tools["DX"], "--dex", "--output=" + str(work / "links.dex"),
        *[str(p.relative_to(classes)) for p in sorted((classes / "com/kraptor").glob(name + "*.class"))], cwd=classes)
    run("baksmali", "d", str(work / "links.dex"), "-o", str(smali))


def dizimom(smali):
    compile_helper(smali, "DiziMomLinks")
    dispatch = "invoke-static {v1, v2, v7, v5, v15}, Lcom/lagradost/cloudstream3/utils/ExtractorApiKt;->loadExtractor("
    replace(smali / "com/byayzen/DiziMom.smali", [
        (dispatch, "new-instance v4, Lcom/kraptor/DiziMomLinks;\n"
         "    invoke-direct {v4, v5}, Lcom/kraptor/DiziMomLinks;-><init>(Lkotlin/jvm/functions/Function1;)V\n"
         "    " + dispatch.replace("v5,", "v4,")),
        ("div.single-item", "article.dd-archive-card", 2),
        ("div.categorytitle a", ".dd-archive-name a"),
        ("div.cat-img img", ".dd-archive-art img"),
        ("div.episode-box", "article.dd-home-episode"),
        ("div.episode-name a", "a.dd-home-card-link"),
        ("invoke-virtual {v10}, Lorg/jsoup/nodes/Element;->text()Ljava/lang/String;\n\n    move-result-object v10\n\n    if-eqz v10, :cond_11c",
         'const-string v11, "title"\n\n    invoke-virtual {v10, v11}, Lorg/jsoup/nodes/Element;->attr(Ljava/lang/String;)Ljava/lang/String;\n\n    move-result-object v10\n\n    if-eqz v10, :cond_11c'),
        ("iput-object v1, v3, Lcom/byayzen/DiziMom$sonBolumler$1;->L$0:Ljava/lang/Object;",
         "move-object v12, v6\n    move-object v11, v10\n    goto :cond_cb"),
        ("div.img img", ".dd-home-thumb img"),
        ('const-string v4, "div.title h1"', '''invoke-static {v1, v13}, Lcom/kraptor/DiziMomLinks;->series(Ljava/lang/String;Lorg/jsoup/nodes/Document;)Ljava/lang/String;
    move-result-object v4
    if-eqz v4, :series_detail
    move-object v1, v4
    goto :cond_7c
    :series_detail
    const-string v4, "h1.dd-series-title, div.title h1"'''),
        ("div.genres a", ".dd-series-genres a, div.genres a"),
        ("div.video-container iframe, div.video iframe, iframe", "iframe[data-src], div.video-container iframe, div.video iframe"),
        ('const-string v4, "src"\n\n    invoke-virtual {v1, v4}, Lorg/jsoup/nodes/Element;->attr',
         'const-string v4, "data-src"\n\n    invoke-virtual {v1, v4}, Lorg/jsoup/nodes/Element;->hasAttr(Ljava/lang/String;)Z\n'
         '    move-result v4\n    if-eqz v4, :plain_src\n    const-string v4, "data-src"\n    goto :read_src\n'
         '    :plain_src\n    const-string v4, "src"\n    :read_src\n    invoke-virtual {v1, v4}, Lorg/jsoup/nodes/Element;->attr'),
    ])


def turkdizileri(smali):
    compile_helper(smali, "Tv8Pages")
    doc = "Lorg/jsoup/nodes/Document;"
    request = "invoke-virtual {v0}, Lcom/byayzen/Tv8;->getMainUrl()Ljava/lang/String;\n\n    move-result-object v4"
    parse = "->getDocument()" + doc + "\n\n    move-result-object v2"
    replace(smali / "com/byayzen/Tv8.smali", [
        (request, 'const-string v4, "https://www.tv8.com.tr/programlar"', 2),
        (parse, parse + "\n    invoke-static {v2}, Lcom/kraptor/Tv8Pages;->catalog(" + doc + ")" + doc, 2),
        ('const-string v6, "li.tabs a.tab[data-id]"', '''invoke-static {v0, v3}, Lcom/kraptor/Tv8Pages;->episodes(Lcom/lagradost/cloudstream3/MainAPI;Lorg/jsoup/nodes/Document;)Ljava/util/List;
    move-result-object v8
    invoke-interface {v8}, Ljava/util/List;->isEmpty()Z
    move-result v6
    if-nez v6, :legacy_tabs
    const/4 v6, 0x0
    goto/16 :cond_132
    :legacy_tabs
    const-string v6, "li.tabs a.tab[data-id]"'''),
        ("    :pswitch_7b\n    const/16 v16, 0x1", '''    :pswitch_7b
    move-object/from16 v0, p1
    const-string v5, "-video.htm"
    invoke-virtual {v0, v5}, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z
    move-result v5
    if-eqz v5, :legacy_mp4
    move-object/from16 v5, p4
    invoke-static {v0, v5}, Lcom/kraptor/Tv8Pages;->play(Ljava/lang/String;Lkotlin/jvm/functions/Function1;)Ljava/lang/Boolean;
    move-result-object v5
    return-object v5
    :legacy_mp4
    const/16 v16, 0x1'''),
    ])
    replace(smali / "com/byayzen/ShowTv.smali", [
        ("div.py-8 div[data-name=box-type6]", "main div.group:has(> a[title][href*=/tanitim/])"),
        ("div[data-name=box-type6]", "main div.group:has(> a[title][href*=/tanitim/])"),
        ("div.relative.py-8 span.block.text-4xl.mb-3", "main h1, div.relative.py-8 span.block.text-4xl.mb-3"),
        ("h2.text-2xl", "main h1, h2.text-2xl"),
        ("    if-eqz v6, :cond_6c5", '''    const-string v12, "main a.activePreview[href*=/videolar/][href*=-bolum-]"
    invoke-virtual {v5, v12}, Lorg/jsoup/nodes/Document;->selectFirst(Ljava/lang/String;)Lorg/jsoup/nodes/Element;
    move-result-object v12
    if-nez v12, :cond_6c5
    if-eqz v6, :cond_6c5'''),
        ("option[data-href*=izle/]", "main a.activePreview[href*=/tum_bolumler/], main a.activePreview[href*=/videolar/][href*=-bolum-]"),
        ('const-string v0, "data-href"', 'const-string v0, "href"'),
        ("invoke-virtual {p0}, Lorg/jsoup/nodes/Element;->text()Ljava/lang/String;\n\n    move-result-object v0",
         r'''const-string v0, "title"
    invoke-virtual {p0, v0}, Lorg/jsoup/nodes/Element;->attr(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    const-string v1, "^.*?([0-9]+\\.\\s*Bölüm).*$"
    const-string v2, "$1"
    invoke-virtual {v0, v1, v2}, Ljava/lang/String;->replaceFirst(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0''', 2),
    ])


def build(output, base, changes):
    output.mkdir(exist_ok=True, parents=True)
    catalog = json.loads(published(base, "plugins.json"))
    for name, version, edit in changes:
        with tempfile.TemporaryDirectory() as temp:
            work = Path(temp)
            package = name + ".cs3"
            (work / package).write_bytes(published(base, package))
            with zipfile.ZipFile(work / package) as archive:
                entries = {key: archive.read(key) for key in archive.namelist()}
            dex = work / "classes.dex"
            dex.write_bytes(entries["classes.dex"])
            smali = work / "smali"
            run("baksmali", "d", str(dex), "-o", str(smali))
            edit(smali)
            run("smali", "a", "-j", "1", str(smali), "-o", str(dex))
            entries["classes.dex"] = dex.read_bytes()
            tools["write_package"](entries, output / package, catalog, name, version)
    (output / "plugins.json").write_text(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n")


if __name__ == "__main__":
    build(Path(sys.argv[1]).resolve(), BASE, [("DiziMom", 63, dizimom), ("Turkdizileri", 34, turkdizileri)])
