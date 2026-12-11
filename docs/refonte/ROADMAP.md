# Roadmap de la refonte GazePlay v2

> Références : [AUDIT](AUDIT.md) · [ARCHITECTURE](ARCHITECTURE.md) · [GAME-SDK](GAME-SDK.md) · [GAZE-COMPAT](GAZE-COMPAT.md) · [ADR](adr/README.md) · [PORTING-STATUS](PORTING-STATUS.md)
>
> Stratégie : **migration incrémentale** (strangler). On ne casse jamais la capacité à livrer ; le nouveau shell exécute les anciens jeux via un pont, puis on les porte un par un. La compatibilité eye-tracker est une **porte de sortie** de chaque phase.

Légende : ☐ à faire · ◐ en cours · ☑ fait

## Indicateurs (mesurés en phase 0, suivis à chaque phase)

| Indicateur | v1 (mesure) | Cible v2 |
|---|---|---|
| Poids des ressources | 393 Mo | ≤ 150 Mo |
| Taille installeur Windows x64 | à mesurer (P0) | −50 % |
| Temps menu → jeu jouable | ≈ 6 s + démarrage JVM | < 1 s |
| Mémoire après 30 min / 10 jeux | à mesurer (P0) | stable (pas de croissance > 10 %) |
| Fichiers à toucher hors du jeu pour en ajouter un | 4+ (cœur) | **0** |
| Fichiers minimum pour un jeu | 4 classes + CSV + map | 1 classe + build + ressources |
| Couverture tests plateforme (gaze-api, sdk, core) | ~0 | ≥ 80 % lignes |
| Vulnérabilités connues (deps) | non suivi | 0 critique / élevée |

---

## Phase 0 — Sécurisation et mesures (sur l'existant)

But : rendre l'existant sûr et mesurable avant de le remplacer. Petites PR sur `developMain`.

- ☑ Audit, architecture cible, ADR, roadmap, outillage Claude (`CLAUDE.md`, `.claude/`)
- ☐ Mesurer les indicateurs v1 (taille installeur, RAM, temps de lancement) → compléter le tableau ci-dessus
- ☐ Supprimer `chmod -R 777` des scripts de lancement, de `package.gradle` et de la CI
- ☐ Ajouter les SHA-256 aux téléchargements JRE / pilotes Tobii (`Verify` du plugin download)
- ☐ Remplacer `Runtime.exec(String)` par `Desktop.open` / `ProcessBuilder` (StatsContext, ConfigurationContext)
- ☐ Retirer les dépendances mortes : `jmf`, `screen-recorder`, `video-recorder-core`, `tobby-transactional-outbox`, `servlet-api`, `rxtx` hors side-projects ; aligner gson/logback/slf4j/jave ; retirer `jcenter`/`mavenLocal`
- ☐ Remplacer `back.gif` (38 Mo) ; supprimer les doublons exacts évidents
- ☐ CI : `check` sur Windows/Linux/macOS, actions épinglées par SHA, `permissions` minimales
- ☑ Décisions : ADR-0005 acceptée (abandon Windows 32 bits), ADR-0008 acceptée (nouveau dépôt v2)
- ☐ En attente (mis de côté le 2026-12-11) : sort d'EyeTribe, de `melordi`/`picto-pick`/`side-projects` ; certificats de signature

**Sortie** : build v1 vert sur 3 OS, plus de `777`, téléchargements vérifiés, indicateurs v1 connus.

## Phase 1 — Nouveau socle de build

- ☐ Gradle 9 + Kotlin DSL, `gradle/libs.versions.toml`, `build-logic/` (plugins `gazeplay.java`, `gazeplay.javafx`, `gazeplay.quality`, `gazeplay.game`, `gazeplay.packaging`)
- ☐ Java 25 LTS + JavaFX correspondant (ADR-0001) ; Spotless (format), Error Prone ou PMD bloquant sur le nouveau code, JaCoCo
- ☐ `gradle/verification-metadata.xml`, configuration cache, build cache
- ☐ Déplacer les modules v1 sous `legacy/` (ils continuent de compiler et d'être livrables)
- ☐ Squelettes vides `platform/*`, `app`, `games/` + règles de dépendance vérifiées
- ☐ Packaging `jlink` + `jpackage` sur les 3 OS (d'abord en empaquetant l'app v1), matrice CI, artefacts
- ☐ Signature Windows / notarisation macOS dans `release.yml` (secrets à fournir)

**Sortie** : un installeur v1 produit par la nouvelle chaîne sur chaque OS, plus petit, signé.

## Phase 2 — Plateforme regard

- ☐ `gaze-api` : `GazeSample`, `GazeSource` SPI, `GazePipeline` (coalescence par frame), `HitTester`, `DwellDetector`, détection de tracker figé
- ☐ `gaze-mouse` (tous OS)
- ☐ `gaze-tobii` backend **JNI** (lib existante, sortie de jitpack) — parité stricte avec v1
- ☐ `gaze-eyetribe` (si conservé)
- ☐ `sdk-testkit` : `GazeSimulator`, `GazeSourceContractTest`
- ☐ Tests unitaires des invariants GAZE-COMPAT §2
- ☐ `gaze-tobii` backend **FFM** derrière `--tracker tobii --tobii-backend ffm`
- ☐ Validation matérielle Windows + Linux (protocole GAZE-COMPAT §4)

**Sortie** : invariants couverts par tests ; validation matérielle consignée ; agent `gaze-compat-guardian` : OK.

## Phase 3 — SDK, services, nouveau shell (v2-alpha)

- ☐ `platform/sdk` (API GAME-SDK §3) + `sdk-processor` (enregistrement + validations)
- ☐ `platform/core` : `AssetManager` (cache LRU borné, chargement asynchrone, redimensionnement), `AudioService` (pool `AudioClip`, `MediaPlayer` libérés), `I18n` (properties par module, repli anglais), `Configuration` (lecture v1 + migration), profils, `StatsRecorder`
- ☐ `ui-kit` : boutons à fixation, jauge, dialogues, thèmes
- ☐ `app` : composition sans Spring, CLI picocli, menu, écran de variantes générique, réglages, profils, écrans de stats
- ☐ Lancement **in-process** avec `GameScope` + test de fuite
- ☐ `legacy-bridge` : tous les jeux v1 jouables dans le nouveau shell
- ☐ Migration i18n : script CSV → properties (plateforme + par jeu)

**Sortie** : v2-alpha installable sur 3 OS avec les 76 jeux (via pont), profils et réglages v1 repris sans perte.

## Phase 4 — Portage des jeux (par vagues)

Chaque jeu : agent `game-porter` → `asset-optimizer` → revue (`java-reviewer`, `gaze-compat-guardian` si besoin). Orchestration : workflow `.claude/workflows/port-games.js`.

- ☐ Vague 0 — référence : `bubbles`, `creampie` (valident le SDK ; on ajuste l'API ici, pas après)
- ☐ Vague 1 — jeux simples à cibles (≤ 500 lignes) : ninja, egg, moles, shooter, scratchcard, divisor, cups, …
- ☐ Vague 2 — sélection / mémoire : whereisit (9 jeux), memory (6 lanceurs → 1 jeu + variantes), magiccards, literacy, opinions, …
- ☐ Vague 3 — complexes : rushhour, sprintFinish, trainSwitches, space, TowerDefense, gazeRace, surviveAgainstRobots, …
- ☐ Vague 4 — évaluations (`gazeplayEval`, fusion avec `gazeplayEvalTest`), mode BERA
- ☐ Suivi dans [PORTING-STATUS](PORTING-STATUS.md)

**Sortie** : `legacy-bridge` plus utilisé par aucun jeu.

## Phase 5 — Données, stats, replay

- ☐ Format de stats v2 versionné + lecteur v1
- ☐ Replay v2 (graine + flux de regard) + import v1
- ☐ Export/suppression des données d'un profil (RGPD)
- ☐ Heatmaps/AOI reconstruits sur le nouveau modèle (suppression de `jave-all-deps` si possible)

## Phase 6 — Durcissement et release v2.0

- ☐ Budgets perf vérifiés en CI (temps de lancement, mémoire, poids)
- ☐ Revue sécurité complète (`security-auditor`), revue accessibilité (contrastes, tailles, temps de fixation)
- ☐ Documentation contributeur : « créer un jeu en 15 minutes »
- ☐ Suppression de `legacy/`, de `legacy-bridge`, des modules morts
- ☐ Décision et exécution ADR-0008 (historique git)
- ☐ Release candidate → validation matérielle → v2.0

---

## Règles de conduite pendant la refonte

1. Une PR = un sujet, revue par `/revue` avant merge.
2. Jamais de changement de gameplay pendant un portage.
3. Toute PR touchant le regard : verdict `gaze-compat-guardian` dans la description.
4. Les décisions structurantes passent par un ADR.
5. Cette roadmap est mise à jour dans la PR qui fait avancer une case.
