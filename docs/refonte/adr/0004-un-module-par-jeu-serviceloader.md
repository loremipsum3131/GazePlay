# ADR-0004 — Un module Gradle par jeu, enregistrement par annotation + ServiceLoader

- Statut : **Acceptée**
- Date : 2026-12-11

## Contexte

Ajouter un jeu impose aujourd'hui de modifier le cœur à 4 endroits (vignettes, CSV i18n, `GameVariantDialog` avec 62 `if`, replay).

## Décision

- `games/<id>/` auto-inclus par `settings.gradle.kts`, plugin `gazeplay.game`.
- `@GazePlayGame` traité par `sdk-processor` : génère `META-INF/services`, valide id/vignette/i18n à la compilation.
- Écran de variantes générique, i18n et ressources dans le module.

## Conséquences

+ Ajouter/retirer un jeu sans toucher au cœur ; compilation incrémentale ; ressources et code d'un jeu au même endroit.
− ~60 modules Gradle : configuration cache et build cache obligatoires.
