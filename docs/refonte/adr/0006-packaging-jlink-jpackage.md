# ADR-0006 — Packaging par jlink + jpackage, CI matricielle, signature

- Statut : **Acceptée**
- Date : 2026-12-11

## Contexte

JRE complets téléchargés sans checksum, InnoSetup via image Docker non épinglée, installeurs non signés, `chmod 777`.

## Décision

- Runtime minimal `jlink`, installeurs natifs `jpackage` construits sur chaque OS en CI.
- Toute ressource téléchargée au build est vérifiée par SHA-256 ; `gradle/verification-metadata.xml` pour les dépendances.
- Signature Windows + signature/notarisation macOS ; SHA-256 publiés.

## Conséquences

+ Artefacts plus petits, reproductibles, de confiance.
− Besoin de certificats (Windows, Apple Developer ID) : coût et gestion des secrets.
