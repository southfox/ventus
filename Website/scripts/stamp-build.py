import re
import sys
from datetime import date
from pathlib import Path

PUBLIC = Path(__file__).resolve().parent.parent / "public"
REPOSITORY = "https://github.com/forescoop/ventus"
MONTHS = {
    "en": ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"],
    "de": ["Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"],
    "es": ["enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"],
    "fr": ["janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre"],
    "pt-BR": ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"],
}
DATE = re.compile(r'<time class="build-date" datetime="[^"]*">[^<]*</time>')
COMMIT = re.compile(r'<a class="build-commit" href="[^"]*">[^<]*</a>')
LANGUAGE = re.compile(r'<html lang="([^"]+)">')


def formatted(day, language):
    month = MONTHS[language][day.month - 1]
    if language == "en":
        return f"{month} {day.day}, {day.year}"
    if language == "de":
        return f"{day.day}. {month} {day.year}"
    if language == "fr":
        return f"{day.day} {month} {day.year}"
    return f"{day.day} de {month} de {day.year}"


def stamp(source, sha, day):
    language = LANGUAGE.search(source).group(1)
    source = DATE.sub(f'<time class="build-date" datetime="{day.isoformat()}">{formatted(day, language)}</time>', source, count=1)
    return COMMIT.sub(f'<a class="build-commit" href="{REPOSITORY}/commit/{sha}">{sha[:7]}</a>', source, count=1)


def main(arguments):
    sha, day = arguments[0], date.fromisoformat(arguments[1])
    public = Path(arguments[2]) if len(arguments) > 2 else PUBLIC
    if not re.fullmatch(r"[0-9a-f]{40}", sha):
        print(f"Not a commit hash: {sha}")
        return 1
    pages = sorted(public.glob("**/about/index.html"))
    for page in pages:
        page.write_text(stamp(page.read_text(), sha, day))
    print(f"Stamped {len(pages)} About pages with {sha[:7]} ({day.isoformat()})")
    return 0 if pages else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
