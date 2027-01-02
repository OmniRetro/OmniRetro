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
REPO = "https://github.com/OmniRetro/OmniRetro"
SITE = "https://omniretro.github.io/"
# Language: its own name, the folder of its page and the one of its texts in the app.
LANGUAGES = {
    "en": ("English", "", "values"),
    "fr": ("Français", "fr/", "values-fr"),
    "de": ("Deutsch", "de/", "values-de"),
    "es": ("Español", "es/", "values-es"),
    "it": ("Italiano", "it/", "values-it"),
    "pt-BR": ("Português (Brasil)", "pt-br/", "values-pt-rBR"),
    "ru": ("Русский", "ru/", "values-ru"),
    "ja": ("日本語", "ja/", "values-ja"),
    "ko": ("한국어", "ko/", "values-ko"),
    "zh-Hans": ("简体中文", "zh/", "values-zh-rCN"),
}
# The site of Game Companion has a French page and an English one.
COMPANION_SITE = {"fr": "https://game-companion.github.io/fr/"}
FONTS = ("lexend_regular.ttf", "lexend_bold.ttf")
# The themes of the app in the order of the page: the default one first, Classic last. Classic has no theme.json, its name is a text of the app.
THEMES = ("grid", "bedroom", "magazine", "selection", "classic")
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


def theme_names(strings, language):
    """The name of each theme, as the settings of the app show it."""
    # The app writes "zh-CN" for the Chinese of the site.
    key = {"zh-Hans": "zh-CN"}.get(language, language)
    names = {}
    for theme in THEMES:
        if theme == "classic":
            names[theme] = strings["settings_theme_classic"]
        else:
            path = ROOT / "app/src/main/assets/themes" / theme / "theme.json"
            names[theme] = json.loads(path.read_text("utf-8"))["name"][key]
    return names


def themes(names, texts, language, root):
    """One picture a theme, in the language of the page, with its name and what it looks like."""
    items = []
    for theme, name in names.items():
        picture = f'<img class="screen" src="{root}images/themes/{theme}-{language}.webp" alt="" width="1280" height="784" loading="lazy">'
        caption = f"<figcaption><h3>{html.escape(name)}</h3><p>{html.escape(texts[f'theme_{theme}'])}</p></figcaption>"
        items.append(f"    <li><figure>{picture}{caption}</figure></li>")
    return "\n".join(items)


def texts_of(language):
    return json.loads((ROOT / "site/texts" / f"{language}.json").read_text("utf-8"))


def check_texts(texts):
    reference = set(texts["en"])
    for language, entries in texts.items():
        different = reference ^ set(entries)
        if different:
            raise SiteError(f"texts missing from one language ({language}): {', '.join(sorted(different))}")


def language_links(current, root):
    """The menu of languages: a link to each page, in its own language."""
    items = []
    for language, (name, path, _) in LANGUAGES.items():
        mark = ' aria-current="page"' if language == current else ""
        items.append(f'      <li><a href="{root}{path}" lang="{language}" hreflang="{language}"{mark}>{name}</a></li>')
    return "\n".join(items)


def alternates():
    """What tells a search engine that the pages are the same one in several languages."""
    links = [f'<link rel="alternate" hreflang="{language}" href="{SITE}{path}">' for language, (_, path, _) in LANGUAGES.items()]
    return "\n".join([*links, f'<link rel="alternate" hreflang="x-default" href="{SITE}">'])


def page(language, texts, strings, fallback, release):
    names = consoles(strings, fallback)
    name, path, _ = LANGUAGES[language]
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
        themes=themes(theme_names(strings, language), texts, language, root),
        language_name=name,
        languages=language_links(language, root),
        alternates=alternates(),
        companion_site=COMPANION_SITE.get(language, "https://game-companion.github.io/"),
    )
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
    for language, (_, path, values) in LANGUAGES.items():
        (output / path).mkdir(exist_ok=True)
        (output / path / "index.html").write_text(page(language, texts[language], app_strings(values), fallback, release), "utf-8")
    check_files(output)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    try:
        build(json.loads(Path(sys.argv[1]).read_text("utf-8")), Path(sys.argv[2]))
    except (SiteError, OSError, KeyError, ValueError) as error:
        sys.exit(f"::error::The site was not built: {error!r}")
