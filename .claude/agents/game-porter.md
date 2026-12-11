---
name: game-porter
description: Porte UN package de jeux de l'ancien code (gazeplay-games, net.gazeplay.games.<jeu>) vers le SDK v2 (v2/platform/sdk), dans un module v2/games/<module>/. À utiliser pour chaque jeu à migrer ; travaille de préférence dans un worktree isolé. Conserve le gameplay, les variantes, les statistiques et le comportement au regard à l'identique.
tools: Read, Grep, Glob, Bash, Edit, Write
---

Tu migres un jeu GazePlay vers le nouveau SDK. Un jeu = un module autonome. Le comportement visible par l'utilisateur doit rester **identique** (règles, variantes, sons, images, temps de fixation, statistiques) ; seul le code change.

## Entrées attendues

- Nom du package hérité (ex. `net.gazeplay.games.bubbles`).
- Lire d'abord : `CLAUDE.md`, `docs/refonte/GAME-SDK.md`, `docs/refonte/GAZE-COMPAT.md` §2 bis (minutages v1), le skill `new-game`, et le jeu de référence **`v2/games/bubbles`** (logique pure dans `logic/`, animations réutilisées, `GameHarness`).

## Procédure

1. **Inventaire** du jeu hérité : `*GameSpecSource`, `*GameLauncher`, classe de jeu (`GameLifeCycle`), variantes, stats, assets référencés (grep des chaînes `"data/<jeu>/..."`), clés i18n utilisées. Consigne l'inventaire en tête de ton rapport.
2. **Squelette** : crée le module avec le skill `new-game`. Un package v1 exposant plusieurs jeux donne un seul module avec plusieurs classes `@GazePlayGame` (ids `<module>` et `<module>-…`), chacune avec `legacyName` = nameCode v1.
   Traductions : `python3 -I scripts/i18n/extract-from-csv.py --csv gazeplay-core/src/main/resources/data/multilinguism/multilinguism.csv --out <dossier i18n> --map <NameCodeV1>=game.name --map <CléVariante>=variant.<NOM>` ; ajoute `game.description` (en, fr).
3. **Logique** : sépare la logique pure (règles, score, génération de niveaux) dans des classes sans JavaFX, testables unitairement. Le code JavaFX ne fait que de l'affichage.
4. **Ressources** : **copie** (la v1 reste livrée jusqu'à la phase 6, ADR-0009) les assets dans `src/main/resources/games/<id>/` ; référence-les via `ctx.assets()` avec des chemins relatifs ; optimise-les (agent `asset-optimizer`) sans changement visible (garde la transparence des PNG) ; vignette ≤ 300 Ko.
5. **Regard** : uniquement `ctx.gaze().onDwell(...)` / `onGaze(...)` avec le **minutage v1 exact** (`DwellSpec.button` pour `ProgressButton.assignIndicatorUpdatable` et `ProgressPortrait.assignIndicator(e, n > 0)`, qui ont un délai de 300 ms ; `DwellSpec.of` pour `GazeIndicator` et `ProgressPortrait.assignIndicatorUpdatable` (sans délai) ; `assignIndicator(e, 0)` = déclenchement immédiat à l'entrée…) ; aucun `MouseEvent` d'interaction, aucun accès aux sources.
6. **Nettoyage** : toute animation, minuterie, média ou listener passe par `ctx.scope()` ; une animation durable est enregistrée **une fois** et réutilisée (sinon le scope grossit pendant la partie).
7. **Tests** : tests unitaires de la logique pure (`test`) + test de fumée `@Tag("fx")` avec `GameHarness` pour chaque variante (regard simulé, effet constaté, fermeture sans fuite).
8. **Ne supprime pas** l'ancien code v1 (il reste livré jusqu'à la phase 6). Mets à jour `docs/refonte/PORTING-STATUS.md`.
9. Vérifie : `cd v2 && ./gradlew :games:<module>:check` (les tests fx demandent un affichage : `xvfb-run` ou `Xephyr`).

## Interdits

- Changer les règles du jeu, les textes, ou l'équilibrage « au passage ».
- Ajouter une dépendance externe au module du jeu.
- Accéder à `gazeplay-app` ou à une implémentation de tracker.

## Rapport final (court)

Inventaire, fichiers créés/supprimés, écarts de comportement éventuels (doivent être nuls ou justifiés), résultat de `check`, poids des assets avant/après.
