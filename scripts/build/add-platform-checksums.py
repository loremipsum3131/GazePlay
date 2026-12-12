#!/usr/bin/env python3
"""Ajoute à v2/gradle/verification-metadata.xml les empreintes SHA-256 des jars JavaFX des AUTRES plateformes.

Gradle n'enregistre que les artefacts résolus sur la machine qui génère le fichier (ex. *-linux.jar) ;
sans ce script, la CI Windows/macOS échoue en « Dependency verification failed ». Les jars sont
téléchargés depuis Maven Central (HTTPS) ; leur SHA-1, publié par la même origine, ne protège que de la
corruption en transit : c'est une confiance au premier usage (TOFU), même niveau que la génération
par Gradle elle-même. Vérification de signature PGP : prévue en phase 6 (verify-signatures).

Usage (depuis la racine du dépôt) :
    python3 -I scripts/build/add-platform-checksums.py v2/gradle/verification-metadata.xml
"""
from __future__ import annotations

import hashlib
import re
import sys
import urllib.request
from pathlib import Path

CENTRAL = "https://repo.maven.apache.org/maven2"
CLASSIFIERS = ["linux", "linux-aarch64", "mac", "mac-aarch64", "win"]
COMPONENT = re.compile(
    r'(<component group="org\.openjfx" name="(javafx-(?:base|graphics|controls|media|fxml|swing|web))" version="([^"]+)">)(.*?)(</component>)', re.S)


def fetch(url: str) -> bytes:
    with urllib.request.urlopen(url, timeout=120) as response:  # noqa: S310 (HTTPS only)
        return response.read()


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__, file=sys.stderr)
        return 2
    path = Path(sys.argv[1])
    xml = path.read_text(encoding="utf-8")
    added = 0

    def complete(match: re.Match) -> str:
        nonlocal added
        start, name, version, body, end = match.groups()
        indent = re.search(r"\n(\s*)<artifact", body)
        pad = indent.group(1) if indent else "         "
        for classifier in CLASSIFIERS:
            jar = f"{name}-{version}-{classifier}.jar"
            if f'name="{jar}"' in body:
                continue
            base = f"{CENTRAL}/org/openjfx/{name}/{version}/{jar}"
            data = fetch(base)
            expected_sha1 = fetch(base + ".sha1").decode().split()[0].strip()
            if hashlib.sha1(data).hexdigest() != expected_sha1:  # noqa: S324 (Maven Central publishes SHA-1)
                raise SystemExit(f"SHA-1 mismatch for {jar}")
            sha256 = hashlib.sha256(data).hexdigest()
            body = body.rstrip() + (f'\n{pad}<artifact name="{jar}">\n{pad}   <sha256 value="{sha256}" '
                                    f'origin="TOFU: Maven Central over HTTPS, transfer checked against its SHA-1 (scripts/build/add-platform-checksums.py)"/>'
                                    f'\n{pad}</artifact>\n{pad[:-3]}')
            added += 1
            print(f"+ {jar}")
        return start + body + end

    xml = COMPONENT.sub(complete, xml)
    path.write_text(xml, encoding="utf-8")
    print(f"{added} artefacts ajoutés")
    return 0


if __name__ == "__main__":
    sys.exit(main())
