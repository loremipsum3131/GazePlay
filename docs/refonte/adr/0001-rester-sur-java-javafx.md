# ADR-0001 — Rester sur Java + JavaFX, monter en LTS récente

- Statut : **Acceptée**
- Date : 2026-12-11

## Contexte

Le produit compte 76 jeux JavaFX et une intégration Tobii en Java. Une réécriture dans un autre moteur (Godot, Unity, Electron, Rust) imposerait de réécrire **tous** les jeux et le pont Tobii avant de livrer quoi que ce soit, avec un risque de régression maximal sur le point le plus sensible (le regard).

## Décision

- Java **25 LTS** (FFM API stable depuis Java 22 → pont Tobii sans JNI possible), JavaFX de la même génération, Gradle 9 + Kotlin DSL. Versions exactes figées en phase 1 dans `gradle/libs.versions.toml`.
- Migration incrémentale (strangler) : le nouveau shell exécute les anciens jeux via `legacy-bridge`, puis on les porte un par un.

## Conséquences

+ Réutilisation de la logique de jeu, livraison continue, risque maîtrisé.
− On conserve les limites de JavaFX (pas de WebP/OGG natifs, multimédia Linux dépendant de libav).

> Note (2026-12-12) : le module `legacy-bridge` cité ici a été retiré (ADR-0010 « Retirée »).
