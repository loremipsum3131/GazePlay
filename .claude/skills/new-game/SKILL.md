---
name: new-game
description: Créer un nouveau jeu GazePlay sur le SDK v2 (module games/<id>/ autonome, classe @GazePlayGame, variantes, i18n, vignette, tests). À utiliser pour « nouveau jeu », « ajouter un jeu », « créer un mini-jeu », ou comme étape de squelette lors d'un portage.
---

# Créer un jeu GazePlay

Contrat de référence : `docs/refonte/GAME-SDK.md` (API implémentée). Jeu de référence à imiter : `v2/games/bubbles`. Tout se passe sous `v2/` (build autonome, ADR-0009).

## 1. Recueillir

- `id` : kebab-case, stable, unique (`ls games/`). Il sert de clé de stats et de CLI : il ne changera plus.
- Catégorie (`GameCategory`), type de stats (`StatsKind` : SHOOT, SELECTION, HIDDEN_ITEMS, EXPLORATION…).
- Variantes : aucune / enum / paramétrique.
- Mécanique de regard : fixation (`onDwell`), poursuite (`track`), entrée/sortie.

## 2. Générer le squelette

```
v2/games/<id>/
├── build.gradle.kts
└── src/
    ├── main/java/net/gazeplay/games/<package>/<Nom>Game.java
    ├── main/java/net/gazeplay/games/<package>/<Nom>Variant.java      (si variantes)
    ├── main/java/net/gazeplay/games/<package>/logic/…                (logique pure)
    ├── main/resources/games/<id>/thumbnail.jpg
    ├── main/resources/games/<id>/i18n/messages.properties             (anglais, référence)
    ├── main/resources/games/<id>/i18n/messages_fr.properties
    └── test/java/net/gazeplay/games/<package>/<Nom>GameTest.java
```

`build.gradle.kts` :
```kotlin
plugins { id("gazeplay.game") }
```
Pas d'autre dépendance : le plugin fournit `platform/sdk` (et `sdk-testkit` en test).

`messages.properties` minimal :
```properties
game.name=…
game.description=…
```

## 3. Règles d'implémentation

- Classe `public final`, constructeur sans argument, implémente `Game<V>`.
- Logique (règles, score, génération) dans `logic/` sans import JavaFX → tests unitaires simples.
- Ressources **uniquement** via `ctx.assets()` avec chemins relatifs (`"images/x.png"`). Jamais `new Image(...)`.
- Regard **uniquement** via `ctx.gaze()` — ne pas écouter `MouseEvent` pour l'interaction (la souris est une source de regard).
- Animations, minuteries, listeners, médias : **toujours** via `ctx.scope()`.
- Textes affichés : `ctx.i18n().text("clé")`.
- Aléatoire : `ctx.random()` (rejouabilité).
- Ressources : respecter les budgets de l'agent `asset-optimizer` (fond ≤ 1920 px JPEG, vignette ≤ 640 px, sons MP3).

## 4. Vérifier

```bash
cd v2
./gradlew :games:<id>:check        # test + fxTest (affichage requis) + verifyGameResources
./gradlew :app:run -PgazeplayHome=/tmp/gp-home --args="--windowed --game <id>"   # jamais le vrai ~/GazePlay
```
Le test de fumée (`GameHarness`, `@Tag("fx")`) doit fixer une cible, constater un effet, et se fermer sans fuite.

## 5. Terminer

- Ajouter le jeu dans `docs/refonte/PORTING-STATUS.md` (section « Nouveaux jeux »).
- Lancer `/revue` avant de proposer la PR.
