#!/usr/bin/env python3
"""Extrait des traductions du CSV v1 (multilinguism.csv) vers des fichiers .properties v2 (UTF-8).

À n'utiliser que pour un jeu qui n'a pas encore ses bundles v2 : les bundles des jeux déjà portés ont été
corrigés à la main (noms de jeux et libellés, 2026-12-12) et ne doivent plus être régénérés depuis le CSV,
qui contient les traductions erronées d'origine.

Usage :
    python3 -I scripts/i18n/extract-from-csv.py \
        --csv .v1/gazeplay-core/src/main/resources/data/multilinguism/multilinguism.csv \
        --out v2/games/bubbles/src/main/resources/games/bubbles/i18n \
        --map ColoredBubbles=game.name --map ToTop=variant.TOP

Chaque --map associe une clé v1 (première colonne du CSV) à une clé v2. --keys-file lit des clés v1
(une par ligne, ou première colonne d'un TSV ; lignes « # » ignorées) reprises telles quelles comme clés v2,
pour les clés v1 contenant « = » ou des espaces (noms de jeux v1 : « Math101: Addition »). Le fichier de base
(messages.properties) reçoit l'anglais ; chaque autre langue ayant au moins une traduction non vide
reçoit messages_<code ISO 639-1>.properties. Les clés déjà présentes dans les fichiers cibles sont
conservées (les valeurs extraites les remplacent).
"""
from __future__ import annotations

import argparse
import csv
import sys
from pathlib import Path

# Codes de langue du CSV v1 -> ISO 639-1 (même table que LegacySettingsReader).
LANGUAGES = {
    "alb": "sq", "ara": "ar", "bel": "be", "chn": "zh", "deu": "de", "ell": "el", "eng": "en", "fin": "fi",
    "fra": "fr", "hin": "hi", "hrv": "hr", "ind": "id", "ita": "it", "jpn": "ja", "nld": "nl", "pol": "pl",
    "por": "pt", "rus": "ru", "spa": "es", "vnm": "vi", "zsm": "ms",
}


def escape(text: str, is_key: bool = False) -> str:
    out = []
    for i, ch in enumerate(text):
        if ch == "\\":
            out.append("\\\\")
        elif ch == "\n":
            out.append("\\n")
        elif ch == "\r":
            out.append("\\r")
        elif ch == "\t":
            out.append("\\t")
        elif ord(ch) < 0x20 or ord(ch) == 0x7f or ch in "\u0085\u2028\u2029":
            # Control characters and Unicode line separators: never written raw (a raw CR would start a new key).
            out.append("\\u%04x" % ord(ch))
        elif ch in "=:" and is_key:
            out.append("\\" + ch)
        elif ch in "#!" and i == 0:
            out.append("\\" + ch)
        elif ch == " " and (i == 0 or is_key):
            out.append("\\ ")
        else:
            out.append(ch)
    return "".join(out)


def read_existing(path: Path) -> dict[str, str]:
    """Raw (still escaped) values by unescaped key, for the files this script writes."""
    values: dict[str, str] = {}
    if path.is_file():
        # Lines end with \n only (the files written here): str.splitlines() would also split on U+2028 etc.
        for line in path.read_text(encoding="utf-8").replace("\r\n", "\n").split("\n"):
            if not line or line.startswith(("#", "!")):
                continue
            key, i = [], 0
            while i < len(line) and line[i] != "=":
                if line[i] == "\\" and i + 1 < len(line):
                    i += 1
                key.append(line[i])
                i += 1
            if i < len(line):
                values["".join(key).strip()] = line[i + 1:]
    return values


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--csv", type=Path, required=True)
    ap.add_argument("--out", type=Path, required=True)
    ap.add_argument("--map", action="append", default=[], metavar="V1_KEY=V2_KEY")
    ap.add_argument("--keys-file", type=Path)
    args = ap.parse_args()

    mapping = dict(item.split("=", 1) for item in args.map)
    if args.keys_file:
        for line in args.keys_file.read_text(encoding="utf-8").splitlines():
            if line.strip() and not line.startswith("#"):
                key = line.split("\t", 1)[0]
                if any(ord(ch) < 0x20 for ch in key):
                    ap.error(f"control character in key {key!r}")
                mapping[key] = key
    if not mapping:
        ap.error("--map or --keys-file is required")
    with args.csv.open(encoding="utf-8", newline="") as f:
        rows = [row for row in csv.reader(f) if row and not row[0].startswith("#")]
    header = rows[0]
    languages = header[1:]
    by_key = {row[0]: row[1:] for row in rows[1:]}

    missing = [k for k in mapping if k not in by_key]
    if missing:
        print(f"Clés absentes du CSV : {missing}", file=sys.stderr)
        return 1

    args.out.mkdir(parents=True, exist_ok=True)
    written = []
    for index, code in enumerate(languages):
        iso = LANGUAGES.get(code)
        if iso is None:
            continue
        values = {}
        for v1_key, v2_key in mapping.items():
            row = by_key[v1_key]
            value = row[index].strip() if index < len(row) else ""
            if value:
                values[v2_key] = value
        if not values:
            continue
        target = args.out / ("messages.properties" if iso == "en" else f"messages_{iso}.properties")
        merged = read_existing(target)
        # Texts with {0}-style arguments go through java.text.MessageFormat, where a single quote must be
        # doubled; texts without arguments are returned as they are (BundleTranslations).
        merged.update({k: escape(v.replace("'", "''") if "{" in v else v) for k, v in values.items()})
        lines = ["# Extracted from the v1 multilinguism.csv by scripts/i18n/extract-from-csv.py"]
        lines += [f"{escape(k, True)}={v}" for k, v in sorted(merged.items())]
        target.write_text("\n".join(lines) + "\n", encoding="utf-8")
        written.append(target.name)
    print(f"{len(written)} fichiers écrits dans {args.out} : {', '.join(sorted(written))}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
