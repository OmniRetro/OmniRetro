"""Builds the site: python3 site/build.py <release.json> <output folder>.

<release.json> is what `gh release view --json tagName,assets` prints. The consoles come from the texts of the app and
the version from the release, so neither is written here. Anything missing stops the build: a broken page is never published.
"""

import html
import json
import re
import shutil
import sys
from pathlib import Path
from string import Template
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parent.parent
REPO = "https://github.com/neolao/OmniRetro"
SITE = "https://neolao.github.io/OmniRetro/"
# Language: the folder of its page and of its texts in the app.
LANGUAGES = {"en": ("", "values"), "fr": ("fr/", "values-fr")}
FONTS = ("lexend_regular.ttf", "lexend_bold.ttf")
GAMES = {
    "ucity": ("uCity", "https://github.com/AntonioND/ucity"),
    "miniplanets": ("Miniplanets", "https://github.com/sikthehedgehog/miniplanets"),
    "dragon": ("Dragon's Castle", "https://github.com/sikthehedgehog/dragon"),
    "tobu": ("Tobu Tobu Girl", "https://github.com/SimonLarsen/tobutobugirl-dx"),
    "shock_lobster": ("Shock Lobster", "https://github.com/tbsp/shock-lobster"),
    "skyland": ("Skyland", "https://github.com/evanbowman/skyland-beta"),
    "thwaite": ("Thwaite", "https://github.com/pinobatch/thwaite-nes"),
    "pspixel": ("PSPixel Dungeon", "https://github.com/Vladiksson/PSPixelDungeon"),
    "stargunner": ("Stargunner", "https://github.com/Tixul/Stargunner"),
}
COMMONS = "https://commons.wikimedia.org/wiki/"
PHOTOS = {
    "evan_amos": ("Evan-Amos", f"{COMMONS}User:Evan-Amos"),
    "photo_7800": ("Atari 7800", f"{COMMONS}File:Atari-7800-Console-Set.png"),
    "photo_dreamcast": ("Dreamcast", f"{COMMONS}File:Dreamcast-Console-Set.png"),
    "photo_pcecd": ("PC Engine CD", f"{COMMONS}File:PC-Engine-Duo-Console-Set.jpg"),
    "by_sa": ("CC BY-SA 3.0", "https://creativecommons.org/licenses/by-sa/3.0/"),
}
# The mark of the launcher icon (ic_launcher_foreground.xml) on its gradient.
ICON = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72"><defs><linearGradient id="g" x2="1" y2="1">\
<stop stop-color="$start"/><stop offset="1" stop-color="$end"/></linearGradient></defs>\
<rect x="18" y="18" width="72" height="72" rx="18" fill="url(#g)"/>\
<path fill="$mark" fill-rule="evenodd" d="$path"/></svg>
"""


class SiteError(Exception):
    pass


def release_of(data):
    """The version, the page and the two APKs of a release, each with its address and its size in megabytes."""
    tag = data["tagName"]
    found = {asset["name"]: asset for asset in data["assets"]}
    apks = []
    for name in (f"OmniRetro-{tag}.apk", f"OmniRetro-{tag}-32bit.apk"):
        if name not in found:
            raise SiteError(f"release {tag} has no {name}")
        apks.append((found[name]["url"], round(found[name]["size"] / 1_000_000)))
    return {"version": tag.removeprefix("v"), "page": f"{REPO}/releases/tag/{tag}", "apk": apks[0], "apk_32": apks[1]}


def app_strings(values):
    path = ROOT / "app/src/main/res" / values / "strings.xml"
    return {node.get("name"): node.text for node in ElementTree.parse(path).getroot().iter("string")}


def consoles(strings, fallback):
    """The name of each console of the app by its id; one kept the same in every language is only in [fallback]."""
    ids = [key.removeprefix("system_") for key in fallback if key.startswith("system_")]
    if not ids:
        raise SiteError("no console found in the texts of the app")
    names = {}
    for console in ids:
        key = f"system_{console}"
        names[console] = strings.get(key, fallback[key]).replace("\\'", "'")
    return names


def tiles(names, root):
    """One tile a console, its picture in images/consoles/ under its id."""
    items = []
    for index, (console, name) in enumerate(names.items()):
        hue = round(index * 360 / len(names))
        picture = f'<img src="{root}images/consoles/{console}.webp" alt="" width="320" height="240" loading="lazy">'
        items.append(f'    <li style="--hue:{hue}">{picture}{html.escape(name)}</li>')
    return "\n".join(items)


def texts_of(language):
    return json.loads((ROOT / "site/texts" / f"{language}.json").read_text("utf-8"))


def check_texts(texts):
    reference = set(texts["en"])
    for language, entries in texts.items():
        different = reference ^ set(entries)
        if different:
            raise SiteError(f"texts missing from one language ({language}): {', '.join(sorted(different))}")


def page(language, texts, names, release):
    path = LANGUAGES[language][0]
    # The link to the English page from itself would be empty, which some browsers read as "nothing".
    root = "../" if path else "./"
    facts = {
        "console_count": len(names),
        "version": release["version"],
        "size": release["apk"][1],
        "size_32": release["apk_32"][1],
    }
    links = {key: f'<a href="{url}">{name}</a>' for key, (name, url) in (GAMES | PHOTOS).items()}
    values = {key: html.escape(text).format(**facts, **links) for key, text in texts.items()}
    values.update(
        lang=language,
        path=path,
        root=root,
        site=SITE,
        repo=REPO,
        apk=release["apk"][0],
        apk_32=release["apk_32"][0],
        release_page=release["page"],
        consoles=tiles(names, root),
    )
    for other in LANGUAGES:
        values[f"{other}_current"] = ' aria-current="page"' if other == language else ""
    return Template((ROOT / "site/template.html").read_text("utf-8")).substitute(values)


def icon():
    colors = ElementTree.parse(ROOT / "app/src/main/res/values/colors.xml").getroot()
    color = {node.get("name"): node.text for node in colors}
    mark = ElementTree.parse(ROOT / "app/src/main/res/drawable/ic_launcher_foreground.xml").getroot()
    path = mark.find("path").get("{http://schemas.android.com/apk/res/android}pathData")
    return Template(ICON).substitute(
        start=color["icon_gradient_start"],
        end=color["icon_gradient_end"],
        mark=color["icon_gamepad"],
        path=" ".join(path.split()),
    )


def check_files(output):
    """Every file a page or the style names is in [output]."""
    for source in [*output.rglob("*.html"), *output.rglob("*.css")]:
        text = source.read_text("utf-8")
        for name in re.findall(r'(?:src|href)="([^"#:]+)"|url\(([^):]+)\)', text):
            target = source.parent / (name[0] or name[1])
            if not target.exists():
                raise SiteError(f"{source.name} names a missing file: {target}")


def build(data, output):
    release = release_of(data)
    texts = {language: texts_of(language) for language in LANGUAGES}
    check_texts(texts)
    fallback = app_strings("values")
    if output.exists():
        shutil.rmtree(output)
    (output / "fonts").mkdir(parents=True)
    for name in FONTS:
        shutil.copy(ROOT / "app/src/main/res/font" / name, output / "fonts")
    shutil.copy(ROOT / "site/style.css", output)
    shutil.copytree(ROOT / "site/images", output / "images")
    (output / "icon.svg").write_text(icon(), "utf-8")
    for language, (path, values) in LANGUAGES.items():
        (output / path).mkdir(exist_ok=True)
        names = consoles(app_strings(values), fallback)
        (output / path / "index.html").write_text(page(language, texts[language], names, release), "utf-8")
    check_files(output)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    try:
        build(json.loads(Path(sys.argv[1]).read_text("utf-8")), Path(sys.argv[2]))
    except (SiteError, OSError, KeyError, ValueError) as error:
        sys.exit(f"::error::The site was not built: {error!r}")
