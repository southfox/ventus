import html
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PUBLIC = ROOT / "public"
LANGUAGES = {"de": "de", "es": "es", "fr": "fr", "pt-BR": "pt-br"}
STATIC_PAGES = ["index.html", "about/index.html", "support/index.html", "privacy/index.html"]
CLIENT_PAGES = ["forecast/index.html", "404.html"]
CLIENT_KEYS = ["Language", "{city} forecast — Ventus"]
LOCAL_LINKS = {"/": "", "/about/": "about/", "/support/": "support/", "/privacy/": "privacy/", "/#download": "#download"}
ATTRIBUTES = ("alt", "title", "aria-label", "content", "placeholder")
UNTRANSLATED = {
    "Ventus", "Windguru", "Open-Meteo.com", "GitHub", "Bariloche", "App Store", "Google Play", "Mac App Store", "Mac", "Apple Watch", "Wear OS",
    "iPhone · iPad · Mac · Apple Watch", "ventus.ar/forecast/bariloche", "admin@ventus.ar", "#07131e", "noindex",
    "↗ 18 km/h", "32 km/h", "English", "Deutsch", "Español", "Français", "Português (Brasil)",
}
TEXT = re.compile(r">([^<>]*)<")
ATTRIBUTE = re.compile(r'\b(' + "|".join(ATTRIBUTES) + r')="([^"]*)"')
ANCHOR = re.compile(r"<a\b[^>]*>")


def normalized(text):
    return " ".join(html.unescape(text).split())


def translatable(text):
    return bool(text) and any(c.isalpha() for c in text) and text not in UNTRANSLATED and not text.startswith(("http", "/", "app-id", "width="))


def texts(source):
    body = re.sub(r"<(script|style)\b.*?</\1>", "", source, flags=re.S)
    found = [normalized(m.group(1)) for m in TEXT.finditer(body)]
    found += [normalized(m.group(2)) for m in ATTRIBUTE.finditer(body)]
    return [t for t in found if translatable(t)]


def translate(source, strings, missing):
    def text(match):
        raw = match.group(1)
        key = normalized(raw)
        if not translatable(key):
            return match.group(0)
        if key not in strings:
            missing.add(key)
            return match.group(0)
        lead = raw[: len(raw) - len(raw.lstrip())]
        trail = raw[len(raw.rstrip()):]
        return ">" + lead + html.escape(strings[key], quote=False) + trail + "<"

    def attribute(match):
        key = normalized(match.group(2))
        if not translatable(key):
            return match.group(0)
        if key not in strings:
            missing.add(key)
            return match.group(0)
        return f'{match.group(1)}="{html.escape(strings[key])}"'

    return ATTRIBUTE.sub(attribute, TEXT.sub(text, source))


def localize_links(source, directory):
    def anchor(match):
        tag = match.group(0)
        if "hreflang=" in tag:
            return tag
        href = re.search(r'href="([^"]*)"', tag)
        if not href or href.group(1) not in LOCAL_LINKS:
            return tag
        return tag.replace(href.group(0), f'href="/{directory}/{LOCAL_LINKS[href.group(1)]}"')

    return ANCHOR.sub(anchor, source)


def mark_current(source, code):
    return source.replace(f'data-lang="{code}">', f'data-lang="{code}" aria-current="true">', 1)


def localized_page(page, code, directory, catalog, missing):
    source = (PUBLIC / page).read_text().replace(' aria-current="true"', "")
    result = source.replace('<html lang="en">', f'<html lang="{code}">', 1)
    result = translate(result, catalog["strings"], missing)
    result = localize_links(result, directory)
    result = mark_current(result, code)
    if page == "privacy/index.html":
        result = re.sub(
            r'(<p class="lede">[^<]*2026</p>)',
            lambda m: m.group(1) + f'\n      <p class="footer-note">{html.escape(catalog["privacyNote"], quote=False)}</p>',
            result,
            count=1,
            flags=re.S,
        )
    return result


def client_catalog(catalogs):
    keys = set(CLIENT_KEYS)
    for page in CLIENT_PAGES:
        keys.update(texts((PUBLIC / page).read_text()))
    data = {}
    for code, catalog in catalogs.items():
        data[code] = {
            "strings": {k: v for k, v in sorted(catalog["strings"].items()) if k in keys},
            "regions": catalog["regions"],
        }
    return "const VENTUS_I18N = " + json.dumps(data, ensure_ascii=False, indent=2) + ";\n"


def outputs():
    catalogs = {code: json.loads((ROOT / "i18n" / f"{code}.json").read_text()) for code in LANGUAGES}
    files = {}
    missing = set()
    for code, directory in LANGUAGES.items():
        for page in STATIC_PAGES:
            files[PUBLIC / directory / page] = localized_page(page, code, directory, catalogs[code], missing)
    for page in STATIC_PAGES:
        source = (PUBLIC / page).read_text()
        if 'aria-current="true"' not in source:
            files[PUBLIC / page] = mark_current(source, "en")
    for page in CLIENT_PAGES:
        for code, catalog in catalogs.items():
            for key in texts((PUBLIC / page).read_text()):
                if key not in catalog["strings"]:
                    missing.add(key)
    for code, catalog in catalogs.items():
        for key in CLIENT_KEYS:
            if key not in catalog["strings"]:
                missing.add(key)
    files[PUBLIC / "i18n-strings.js"] = client_catalog(catalogs)
    return files, missing


def main():
    check = "--check" in sys.argv
    files, missing = outputs()
    if missing:
        print("Missing translations:\n  " + "\n  ".join(sorted(missing)))
        return 1
    stale = []
    for path, content in files.items():
        if check:
            if not path.exists() or path.read_text() != content:
                stale.append(path.relative_to(ROOT))
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(content)
    if stale:
        print("Localized pages are out of date; run python3 Website/scripts/localize.py:\n  " + "\n  ".join(map(str, stale)))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
