"""Tests of the site: python3 -m unittest discover site"""

import re
import tempfile
import unittest
from pathlib import Path
from unittest import mock

import build


def release(tag="v9.8.7", names=("OmniRetro-v9.8.7.apk", "OmniRetro-v9.8.7-32bit.apk")):
    assets = [{"name": name, "size": 97_400_000, "url": f"https://example.org/{name}"} for name in names]
    return {"tagName": tag, "assets": assets}


class SiteTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.output = Path(folder.name) / "out"

    def pages(self, data=None):
        build.build(data or release(), self.output)
        return [(self.output / path).read_text("utf-8") for path in ("index.html", "fr/index.html")]

    def every_page(self):
        build.build(release(), self.output)
        return {language: (self.output / path / "index.html").read_text("utf-8") for language, (_, path, _) in build.LANGUAGES.items()}

    def test_each_page_links_the_two_apks_of_the_release(self):
        for page in self.pages():
            self.assertIn('href="https://example.org/OmniRetro-v9.8.7.apk"', page)
            self.assertIn('href="https://example.org/OmniRetro-v9.8.7-32bit.apk"', page)
            self.assertIn("releases/tag/v9.8.7", page)
            self.assertIn("9.8.7", page)

    def test_the_readme_lists_every_console_of_the_app_and_no_other(self):
        readme = (build.ROOT / "README.md").read_text("utf-8")
        table = readme.split("\n## Consoles\n")[1].split("\n## ")[0]
        names = re.findall(r"^\| ([^|]+) \| `", table, re.MULTILINE)
        strings = build.app_strings("values")
        self.assertCountEqual(build.consoles(strings, strings).values(), names)
        self.assertIn(f"from {len(names)} systems", readme)

    def test_the_readme_lists_every_required_bios_and_no_other(self):
        readme = (build.ROOT / "README.md").read_text("utf-8")
        table = readme.split("\n### BIOS files\n")[1].split("\n## ")[0]
        names = [name for row in re.findall(r"^\| .+", table, re.MULTILINE) for name in re.findall(r"`([^`]+)`", row)]
        catalog = (build.ROOT / "app/src/main/kotlin/dev/neolao/omniretro/bios/BiosCatalog.kt").read_text("utf-8")
        constants = dict(re.findall(r'const val (\w+) = "([^"]+)"', catalog))
        required = re.findall(r'BiosEntry\("\w+", (\w+), .*required = true\)', catalog)
        self.assertEqual(catalog.count("required = true)"), len(required))
        self.assertCountEqual([constants[name] for name in required], names)

    def test_lists_every_console_of_the_app(self):
        english, french = self.pages()
        strings = (build.ROOT / "app/src/main/res/values/strings.xml").read_text("utf-8")
        count = len(re.findall(r'<string name="system_', strings))
        self.assertGreater(count, 20)
        for page in (english, french):
            self.assertEqual(count, page.count("<li style="))
            self.assertIn(">Mega Drive</li>", page)
            self.assertEqual(count, len(set(re.findall(r'src="[./]+images/consoles/(\w+)\.webp"', page))))
        self.assertIn(f"{count} systems", english)
        self.assertIn(f"{count} consoles", french)

    def test_each_page_says_its_language_and_links_the_nine_others(self):
        pages = self.every_page()
        self.assertEqual(10, len(pages))
        for language, page in pages.items():
            self.assertIn(f'<html lang="{language}">', page)
            self.assertEqual([language], re.findall(r'hreflang="([\w-]+)" aria-current="page"', page))
            self.assertCountEqual(pages, re.findall(r'<li><a href="[^"]+" lang="([\w-]+)"', page))
            self.assertCountEqual([*pages, "x-default"], re.findall(r'<link rel="alternate" hreflang="([\w-]+)"', page))
        self.assertIn('href="./fr/"', pages["en"])
        self.assertIn('href="../"', pages["fr"])
        self.assertIn('href="../pt-br/"', pages["ja"])

    def test_the_site_has_the_languages_of_the_app_and_no_other(self):
        folders = [path.parent.name for path in (build.ROOT / "app/src/main/res").glob("values*/strings.xml")]
        self.assertCountEqual(folders, [values for _, _, values in build.LANGUAGES.values()])

    def test_every_text_file_belongs_to_a_language_of_the_site(self):
        files = {path.stem for path in (build.ROOT / "site/texts").glob("*.json")}
        self.assertEqual(set(build.LANGUAGES), files)

    def test_loads_nothing_from_another_site_and_runs_no_script(self):
        for page in self.every_page().values():
            self.assertNotIn("<script", page)
            self.assertEqual([], re.findall(r'src="https?:', page))
        self.assertNotIn("http", (self.output / "style.css").read_text("utf-8"))

    def test_no_placeholder_is_left(self):
        for page in self.every_page().values():
            self.assertEqual([], re.findall(r"\$\w+|\{\w+\}", page))

    def test_the_android_version_is_the_one_the_app_needs(self):
        self.assertIn("minSdk = 23\n", (build.ROOT / "app/build.gradle.kts").read_text("utf-8"))
        self.assertIn("Android 6 ", self.pages()[0])

    def test_refuses_a_release_without_its_32_bit_apk(self):
        with self.assertRaisesRegex(build.SiteError, "32bit"):
            build.build(release(names=("OmniRetro-v9.8.7.apk",)), self.output)
        self.assertFalse(self.output.exists())

    def test_refuses_a_text_missing_from_one_language(self):
        texts = {"en": {"a": "x", "b": "y"}, "fr": {"a": "x"}}
        with self.assertRaisesRegex(build.SiteError, "b"):
            build.check_texts(texts)

    def test_refuses_a_console_without_a_picture(self):
        strings = build.app_strings("values") | {"system_new": "New console"}
        with mock.patch.object(build, "app_strings", return_value=strings):
            with self.assertRaisesRegex(build.SiteError, "new.webp"):
                build.build(release(), self.output)

    def test_no_picture_of_a_console_is_left_unused(self):
        strings = build.app_strings("values")
        pictures = [path.stem for path in (build.ROOT / "site/images/consoles").iterdir()]
        self.assertCountEqual(build.consoles(strings, strings), pictures)

    def test_shows_every_theme_of_the_app_under_its_name_there(self):
        folders = [path.name for path in (build.ROOT / "app/src/main/assets/themes").iterdir() if path.is_dir()]
        self.assertCountEqual(folders, build.THEMES)
        pages = self.every_page()
        for language, page in pages.items():
            self.assertEqual(list(build.THEMES), re.findall(rf'src="[./]+images/themes/(\w+)-{language}\.webp"', page))
        self.assertIn("<h3>La chambre</h3>", pages["fr"])
        self.assertIn("<h3>Classique</h3>", pages["fr"])
        self.assertIn("<h3>杂志</h3>", pages["zh-Hans"])

    def test_refuses_a_missing_image(self):
        with mock.patch.object(build.shutil, "copytree"):
            with self.assertRaisesRegex(build.SiteError, "images"):
                build.build(release(), self.output)


if __name__ == "__main__":
    unittest.main()
