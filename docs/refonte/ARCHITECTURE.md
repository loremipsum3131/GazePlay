# Architecture cible — GazePlay v2

> Statut : **proposée** (validée au fil des ADR dans `docs/refonte/adr/`).
> Principes : une seule JVM, zéro code spécifique à un jeu dans l'application, un jeu = un module autonome, compatibilité eye-tracker garantie par contrat et par tests.

## 1. Vue d'ensemble

```
                 ┌─────────────────────────── app (shell) ───────────────────────────┐
                 │ CLI · menu · profils · réglages · écrans de stats · lanceur        │
                 └──────────────┬───────────────────────────────┬────────────────────┘
                                │ ServiceLoader<Game>           │
          ┌─────────────────────▼──────────┐         ┌──────────▼──────────┐
          │ games/<id>  (1 module par jeu)  │  ───▶   │ platform/sdk (API)  │
          └─────────────────────────────────┘         └──────────┬──────────┘
                                                                 │ implémentée par
   ┌──────────────────────┬────────────────────┬─────────────────▼───────────────┐
   │ platform/gaze-api    │ platform/core      │ platform/ui-kit                  │
   │ GazeSource SPI,      │ assets (cache),    │ boutons à fixation, jauges,      │
   │ pipeline, dwell      │ audio, i18n, stats,│ dialogues, thèmes                │
   └──────┬───────────────┘ config, profils    └─────────────────────────────────┘
          │ SPI
   ┌──────▼─────────┬──────────────────┬───────────────────┐
   │ gaze-mouse     │ gaze-tobii       │ gaze-eyetribe     │
   │ (tous OS)      │ JNI hérité + FFM │ (déprécié)        │
   └────────────────┴──────────────────┴───────────────────┘
```

## 2. Arborescence

Toute l'arborescence ci-dessous est relative au dossier `v2/` (build Gradle autonome, ADR-0009).

```
build-logic/                 convention plugins Gradle (java, javafx, quality, game, packaging)
gradle/libs.versions.toml    catalogue de versions unique
platform/
  gaze-api/                  modèle de regard, SPI GazeSource, pipeline, détection de fixation (sans dépendance UI lourde)
  gaze-mouse/                source souris (et logiciels qui pilotent le curseur)
  gaze-tobii/                source Tobii : backend JNI hérité (défaut) + backend FFM (Stream Engine direct)
  gaze-eyetribe/             source EyeTribe (dépréciée, optionnelle)
  sdk/                       API publique des jeux (seule dépendance autorisée d'un jeu)
  sdk-processor/             processeur d'annotations : enregistrement + validation à la compilation
  sdk-testkit/               GameHarness, GazeSimulator, assertions de fuite
  core/                      implémentations : AssetManager, AudioService, I18n, StatsRecorder, Configuration, Profils
  ui-kit/                    composants UI partagés
app/                         application : point d'entrée, menu, réglages, stats, « Chantons » (seul accès réseau, ADR-0017), packaging jpackage
games/<id>/                  un module par jeu, auto-inclus par settings.gradle.kts
scripts/                     outils (audit d'assets, migration i18n, …)
docs/refonte/                audit, roadmap, ADR, contrats
```

## 3. Règles de dépendance (vérifiées par le build)

| Module | Peut dépendre de | Ne doit JAMAIS dépendre de |
|---|---|---|
| `games/*` | `platform/sdk` (+ `sdk-testkit` en test) | `app`, `core`, `gaze-*` impl., autre jeu |
| `platform/sdk` | JavaFX, `gaze-api` (types publics) | `core`, `app` |
| `platform/core` | `sdk`, `gaze-api` | `app`, `games/*` |
| `gaze-*` impl. | `gaze-api` | JavaFX scene graph, `sdk`, `core` |
| `app` | tout `platform/*` ; jeux en `runtimeOnly` | code d'un jeu particulier |

Le convention plugin `gazeplay.game` fige ces règles (un jeu ne voit que le SDK sur son classpath de compilation).

## 4. Chaîne du regard

```
GazeSource (thread du pilote) ──► GazeSample(xPx, yPx, tNanos, valid, source)
        │  file sans verrou, on garde le dernier échantillon (+ historique court pour le lissage)
        ▼
GazePipeline (pulse JavaFX, AnimationTimer) ──► filtre optionnel (moyenne glissante / 1€)
        ▼
HitTester : uniquement les cibles enregistrées ET visibles ; index par bounds écran recalculés au layout
        ▼
GazeEvent GAZE_ENTERED / GAZE_MOVED / GAZE_EXITED (sémantique identique à v1) + DwellDetector (FIXATION_LENGTH)
```

- **Un échantillon traité par frame** (60 Hz) au lieu d'un `Platform.runLater` par échantillon et par nœud.
- **La souris est une source comme une autre** : les jeux n'écoutent que le regard ; plus de double code souris/regard.
- Détection d'un tracker « figé » (échantillons identiques à `0.5,0.5` pendant N s) → bandeau d'alerte non bloquant.
- Multi-écran : conversion ratio → pixels avec la géométrie de l'écran **où se trouve la fenêtre**, recalculée à chaque déplacement.
- Détails et garanties : `GAZE-COMPAT.md`.

## 5. Cycle de vie d'un jeu (in-process)

1. Le menu liste les `GameDescriptor` (issus des annotations, sans instancier les jeux).
2. Sélection → écran de variante **générique** (construit depuis les métadonnées de la variante).
3. `app` crée un `GameScope` + `GameContext`, instancie le jeu, appelle `start(ctx, variant)`.
4. Pendant la partie, tout ce qui vit (animations, minuteries, listeners, médias, cibles de regard) est enregistré dans le scope.
5. Sortie → `scope.close()` libère tout dans l'ordre inverse, puis vérification (en dev/test) qu'aucune référence au jeu ne survit (`WeakReference` + GC).

Plus de nouvelle JVM par partie, plus de `sleep(6000)`, plus de Spring.

## 6. Données

| Donnée | v1 | v2 |
|---|---|---|
| Config globale | `~/GazePlay/GazePlay.properties` | même fichier relu (clés conservées) + `config.json` versionné ; migration automatique, sauvegarde `.bak` |
| Profils | `~/GazePlay/profiles/<nom>/` | même emplacement, migration en place, réversible |
| Stats | fichiers par session | format JSON versionné ; lecteur v1 conservé pour l'historique |
| Données des jeux (meilleurs scores, dernière image…) | `statistics/<jeu>/highscore(s).dat` (biboulejump, space), `data/colors/` + `COLORS_DEFAULT_IMAGE` (colors) | `<profil>/data/<id>/<clé>.txt` et `<clé>.png` par `ctx.storage()` ; fichiers v1 relus en lecture seule (ADR-0014) |
| Rapports de résultats (gazeplayEval) | texte UTF-16 et XLSX (Apache POI) avec l’identité de la personne, dans `statistics/<jeu>/<date>/` | CSV sans identité `statistics/<jeu>/<date>/<horodatage>-report.csv` par `ctx.report()`, exporté, supprimé et purgé avec les statistiques (ADR-0015) |
| Fichiers de l’utilisateur (évaluations, images) | `FILE_DIR` lu directement par les jeux | lecture seule et confinée par `ctx.userFiles(dossier)` / `ctx.userImages(dossier)`, jamais d’écriture |
| Replay | JSON + liste de jeux en dur | format v2 piloté par le SDK (graine + flux de regard) ; import v1 |
| i18n | `multilinguism.csv` global | `messages_<lang>.properties` UTF-8 par module (jeu ou plateforme) ; script de migration depuis le CSV |

**Cohabitation avec la 1.x** : la 1.x et Rebond peuvent être installées sur la même machine et partagent ce dossier (`GazePlay.properties`, `profiles/`, `statistics/`, données des jeux). Rebond n'exécute plus aucun code 1.x : le pont qui lançait les jeux non portés avec la distribution 1.x (`legacy-bridge`, ADR-0010) est retiré depuis le 2026-12-12, tous les jeux étant portés. Les statistiques v2 sont rangées sous le nom v1 du jeu (`legacyName`), à côté de celles de la 1.x.

## 7. Packaging

- `jlink` : runtime minimal (modules JDK réellement utilisés + JavaFX), au lieu d'un JRE complet téléchargé.
- `jpackage` : `.msi`/`.exe` (Windows), `.deb`/`.rpm` + AppImage (Linux), `.dmg` (macOS arm64/x64).
- Profils de distribution (AFSR, BERA) = **même binaire** + fichier de profil (`--profile afsr`) au lieu de builds dupliqués.
- Matrice CI par OS, signature et notarisation au job de release. Voir `.claude/skills/build/SKILL.md`.
