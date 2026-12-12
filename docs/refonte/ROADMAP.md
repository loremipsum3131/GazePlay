# Roadmap de la refonte GazePlay v2

> Références : [AUDIT](AUDIT.md) · [ARCHITECTURE](ARCHITECTURE.md) · [GAME-SDK](GAME-SDK.md) · [GAZE-COMPAT](GAZE-COMPAT.md) · [ADR](adr/README.md) · [PORTING-STATUS](PORTING-STATUS.md)
>
> Stratégie : **migration incrémentale** (strangler). On ne casse jamais la capacité à livrer ; le nouveau shell exécute les anciens jeux via un pont, puis on les porte un par un (tous portés : pont retiré le 2026-12-12). La compatibilité eye-tracker est une **porte de sortie** de chaque phase.

Légende : ☐ à faire · ◐ en cours · ☑ fait

## Indicateurs (mesurés en phase 0, suivis à chaque phase)

| Indicateur | v1 (mesure) | Cible v2 |
|---|---|---|
| Poids des ressources | 393 Mo (355 Mo après phase 0) | ≤ 150 Mo |
| Archive Linux x64 (`linuxDistTar`) | ≈ 768 Mo (730 Mo mesurés sans `back.gif`) → **562 Mo** après phase 0 | ≤ 250 Mo |
| Démarrage app → fenêtre | 4,5 s (médiane de 3, Linux, `scripts/measure/startup.py`) | < 2,5 s |
| Temps menu → jeu jouable | nouvelle JVM : 4,8 s jusqu'à la fenêtre du jeu (écran de chargement fixe de 6 s côté menu) | < 1 s |
| Mémoire au menu (RSS) | 472 Mo | < 300 Mo |
| Mémoire pendant une partie | ≈ 950 Mo (2 JVM : menu 472 Mo + jeu 478 Mo) | < 400 Mo (1 JVM) |
| Mémoire après 30 min / 10 jeux | non mesurable en v1 (1 JVM par jeu) | stable (pas de croissance > 10 %) |
| Fichiers à toucher hors du jeu pour en ajouter un | 4+ (cœur) | **0** |
| Fichiers minimum pour un jeu | 4 classes + CSV + map | 1 classe + build + ressources |
| Couverture tests plateforme (gaze-api, sdk, core) | ~0 | ≥ 80 % lignes |
| Vulnérabilités connues (deps) | non suivi | 0 critique / élevée |

---

## Phase 0 — Sécurisation et mesures (sur l'existant)

But : rendre l'existant sûr et mesurable avant de le remplacer. Petites PR sur `developMain`.

- ☑ Audit, architecture cible, ADR, roadmap, outillage Claude (`CLAUDE.md`, `.claude/`)
- ☑ Indicateurs v1 mesurés (archive Linux, démarrage, mémoire) — l'installeur Windows sera mesuré au premier passage de la CI de release
- ☑ Supprimer `chmod -R 777` : scripts de lancement (remplacé par `chmod u+x` ciblé sur `java`/`jspawnhelper`), permissions explicites dans les archives, `installer.gradle`, `package.gradle`, CI (seul le dossier de sortie InnoSetup reste inscriptible, l'image tournant en uid 1000)
- ☑ SHA-256 vérifiés pour tous les téléchargements du build (`gradle/checksums.gradle` : JRE Zulu/Temurin, OpenJFX, pilotes Tobii) ; cache déplacé hors de `~/.m2` ; image InnoSetup épinglée par digest
- ☑ `Runtime.exec(String)` remplacé par `FileExplorer` (Desktop / ProcessBuilder, hors thread FX, testé) ; corrige aussi le chemin `C:\Users\…` codé en dur et la commande Linux invalide
- ☑ Dépendances : retrait de `jmf`, `screen-recorder`, `tobby-transactional-outbox` (tirait Kafka/JDBC/HSQLDB/Flyway), `servlet-api`, `rxtx` hors side-projects, EyeTribe hors commons ; alignement gson 2.9.0 / logback 1.2.11 / slf4j 1.7.36 / jave 3.3.1 (corrige un `NoClassDefFoundError` latent dans l'export vidéo AOI) ; `jcenter`/`mavenLocal` retirés, jitpack restreint à 2 groupes. **`video-recorder-core` conservé** : il fournit `org.monte.screenrecorder` utilisé par `Stats`
- ☑ **Build v1 réparé** : `eyetribe-java:0.9.77` introuvable depuis la fermeture de JCenter → SDK vendorisé (`third-party/eyetribe-java`, BSD-2-Clause)
- ☑ Tests isolés du vrai dossier utilisateur (`user.home` jetable) — les tests v1 écrasaient `~/GazePlay/GazePlay.properties`
- ☑ `back.gif` (38 Mo, plus référencé depuis 2018) supprimé
- ☐ Doublons exacts : traités jeu par jeu au portage (phase 4)
- ◐ CI : compilation + tests sur Windows/Linux/macOS, actions épinglées par SHA, `permissions` minimales (à valider au premier push ; les tests v1 en échec sont connus, voir AUDIT §5 bis)
- ☑ Lanceurs Unix réécrits depuis un modèle unique : chemins résolus depuis le script, plus d'arrêt silencieux sans pilotes Tobii (`set -e` + `grep`), plus de `read -p` incompatible `dash`, profils AFSR/BERA enfin transmis hors Windows, scripts ARM renommés (`amr` → `arm`, l'archive ARM n'avait aucun lanceur), réparation des installations laissées en 777
- ☑ Mises à jour de sécurité sans changement d'API : logback 1.2.13, commons-io 2.22.0, org.json 20260814 ; ffmpeg des autres plateformes retiré de chaque archive (archive Linux 730 → 562 Mo)
- ☑ Vérification SHA-256 aussi au moment de l'extraction ; CD : extraction `download-artifact` corrigée, action S3 tierce remplacée par l'AWS CLI ; release : permissions au niveau du job, plus d'action tierce dans le job qui détient le jeton
- ☐ Reste à traiter (audit sécurité phase 0) :
  - ☐ ffmpeg (jave) extrait et réutilisé depuis `/tmp/jave` partagé sans contrôle → `FFMPEGLocator` privé ou `-Djava.io.tmpdir` utilisateur
  - ☐ `gradle/verification-metadata.xml` + `exclusiveContent` pour jitpack
  - ☐ JRE embarqués 17.0.2 (2022) → dernier correctif 17.0.x (ou bascule v2) ; Gradle 7.3.3 → 7.6.x avec `distributionSha256Sum`
  - ☐ `poi-ooxml` 4.0.0 (XXE) → 5.x (API à vérifier dans `GazeplayEval`)
  - ☐ Pilotes Tobii Linux : provenance (somme figée au premier téléchargement, aucune somme amont publiée)
  - ☐ Release : séparer build (lecture seule) et publication (écriture) ; clés AWS statiques → OIDC
  - ☐ Lanceurs Windows `.bat` : chemins relatifs au dossier courant (non modifiés faute de test Windows)
  - ☐ Code mort à supprimer : `LatestNewsPopup` (WebView non appelée), `TobiiDllUtils`/`DllUtils` (non appelés)
- ☑ Décisions : ADR-0005 acceptée (abandon Windows 32 bits), ADR-0008 acceptée (nouveau dépôt v2)
- ☐ En attente (mis de côté le 2026-12-11) : sort d'EyeTribe, de `melordi`/`picto-pick`/`side-projects` ; certificats de signature

**Sortie** : build v1 vert sur 3 OS, plus de `777`, téléchargements vérifiés, indicateurs v1 connus.

## Phase 1 — Nouveau socle de build

- ◐ Build autonome `v2/` (ADR-0009) : Gradle 9.9.4 (wrapper avec SHA-256) + Kotlin DSL, `v2/gradle/libs.versions.toml`, `v2/build-logic/` — conventions `gazeplay.java-conventions`, `gazeplay.javafx-conventions`, `gazeplay.game` et `gazeplay.packaging` en place (plugins `gazeplay.java`, `gazeplay.javafx`, `gazeplay.quality`, `gazeplay.game`, `gazeplay.packaging`)
- ☑ Java 25 LTS (toolchain auto-provisionnée, `-Xlint:all -Werror`, Error Prone, Spotless, JaCoCo) + JavaFX 25.0.5.1 au catalogue (ADR-0001) ; Spotless (format), Error Prone ou PMD bloquant sur le nouveau code, JaCoCo
- ☑ `v2/gradle/verification-metadata.xml` (SHA-256 de 163 composants, vérifié à froid), configuration cache, build cache, dépôts centralisés (`FAIL_ON_PROJECT_REPOS`)
- ◐ Squelette `platform/gaze-api` ; inclusion automatique de `games/*` ; `app`, `sdk`, `core` et règles de dépendance vérifiées à venir
- ◐ Packaging `jlink` + `jpackage` (convention `gazeplay.packaging`, ADR-0006) : runtime minimal (modules JDK mesurés par `jdeps` et revérifiés à chaque empaquetage, JavaFX lié depuis les jmods OpenJFX téléchargés en HTTPS avec SHA-256 vérifié), image, `.deb` + `.tar.gz` (Linux x64), `.msi` (Windows x64), `.dmg` (macOS arm64 et x64), `SHA256SUMS` ; natifs Tobii seulement sous Windows x64 et Linux x64  ; la distribution 1.x optionnelle dans `legacy/` (`-PlegacyDistribution`, manifeste SHA-256) a été retirée avec le pont le 2026-12-12. CI `.github/workflows/v2.yml` (check sur 3 OS, installeurs en artefacts). Vérifié sous Linux (image lancée, jeu 1.x lancé depuis l'image) ; **Windows et macOS : à valider au premier passage de la CI**
- ☐ Signature Windows / notarisation macOS dans `release.yml` (secrets à fournir)

**Sortie** : un installeur v1 produit par la nouvelle chaîne sur chaque OS, plus petit, signé.

## Phase 2 — Plateforme regard

- ☑ `gaze-api` : `GazeSample`, `ScreenGeometry` (multi-écran), SPI `GazeSource`, `SampleQueue` (tous les échantillons d'une frame en une passe), `GazeDispatcher` (entrée/déplacement/sortie, cibles inactives, désinscription, perte prolongée du regard), `DwellDetector`, `FrozenTrackerDetector` — sémantique alignée sur v1 après revue (délai 300 ms des boutons, réactivation sous le regard, ordre sortie/entrée), voir GAZE-COMPAT §2 bis — 29 tests, 92 % lignes
- ☐ Boucle par frame (`GazePipeline` JavaFX) : en phase 3 avec le SDK
- ☑ `gaze-mouse` (tous OS) : jamais d'échantillon invalide ⇒ sorties immédiates comme v1
- ☑ `gaze-tobii` backend **JNI** (`TobiiJniGazeSource`) — même échantillonnage que v1 (10 ms), conversion multi-écran, panne native et tracker absent → `UNAVAILABLE` sans plantage ; jitpack limité à cet unique artefact (`exclusiveContent`) et hash verrouillé — 9 tests dont un d'intégration avec la vraie bibliothèque
- ☐ `gaze-eyetribe` (si conservé)
- ◐ Suite de contrat `GazeSourceContract` (test fixtures de `gaze-api`), appliquée à la source Tobii ; `GazeSimulator` à venir
- ◐ Tests unitaires des invariants GAZE-COMPAT §2 : invariants 1, 2, 3, 4, 6 couverts ; 5 (absence de tracker) et 7 (configuration) avec les sources et `core`
- ◐ `gaze-tobii` backend **FFM** derrière `--tracker tobii --tobii-backend ffm` : `TobiiFfmGazeSource` implémentée, désactivée par défaut. Même binaire Stream Engine que la v1, extrait avec vérification SHA-256 dans un dossier privé de la v2. Validité Tobii et reconnexion gérées. Testé sans matériel (contrat, vraie bibliothèque sous Linux x64, absence de tracker, aucune fuite) ; reste la validation matérielle (GAZE-COMPAT §4 ter) avant toute bascule du défaut
- ☐ Validation matérielle Windows + Linux (protocole GAZE-COMPAT §4)

**Sortie** : invariants couverts par tests ; validation matérielle consignée ; agent `gaze-compat-guardian` : OK.

## Phase 3 — SDK, services, nouveau shell (v2-alpha)

- ☑ `platform/sdk` (API GAME-SDK §3) + `sdk-processor` (enregistrement `META-INF/services`, validations, plusieurs jeux par module, `legacyName` v1)
- ◐ `platform/core` : ressources par session (décodage à la taille utile), `AudioClip`, traductions (bundle du jeu puis commun, repli anglais), lecture de la configuration v1 (clés actuelles et pré-2022), catalogue, `GameSession` + `GameScope`, `FxGazeService` (deux canaux souris/tracker comme v1), profils v1 (`~/GazePlay/profiles/<nom>/`, noms validés ; profils et `profiles/` en lien symbolique suivis comme en v1, réglages et statistiques confinés au dossier réel du profil), écriture des réglages (`SettingsWriter` : clés modifiées seulement, clés inconnues conservées, format `Properties.store` ISO-8859-1, écriture atomique, `.bak` avant la première écriture v2 ; aller-retour testé sur les fichiers v1) — reste : persistance des stats, création/édition/suppression de profils (toujours en 1.x)
- ◐ `ui-kit` : tuiles à fixation avec jauge et thème de base dans `app` ; à extraire en module quand un 2ᵉ consommateur apparaît
- ◐ `app` : composition sans Spring, CLI picocli compatible v1 (`--game` accepte l'id v2 ou le nom v1, `--variant`), menu par catégories (clic, comme v1), écran de variantes générique, touche de sortie `QUIT_KEY`, alerte unique « tracker indisponible », avis si le tracker configuré n'est pas pris en charge, `--user` / `--default-user`, écran « Qui joue ? » au démarrage quand il existe des profils (tuiles image + nom, regard ou clic), écran de réglages (tuile au clic seul : langue, eye-tracker avec redémarrage annoncé et Tobii masqué sous macOS, fixation, vitesse, volumes, fond, jauge, `GAZE_DRIVEN_CURSOR`) appliqués au prochain jeu — reste : écrans de stats, défilement du menu, validation par le gardien du regard et l'auditeur sécurité ; choix du jeu au regard avec jauge et défilement au regard (décision du 2026-12-11), bouton Accueil au clic seul
- ☑ Choix des jeux affichés sur l'écran d'accueil, par profil (réglages, section « Jeux affichés sur l'écran d'accueil » : une carte image + nom par jeu v2, à cocher) : clé v2 `HIDDEN_GAMES` (ids v2 masqués, séparés par des virgules ; ignorée et conservée par la v1). Tous les jeux, nouveaux compris, sont affichés par défaut
- ☑ Lancement **in-process** avec `GameScope` + test de fuite automatique (`GameHarness` : scope vide, cibles désinscrites, jeu récupérable par le GC)
- ☑ `legacy-bridge` (ADR-0010) : a servi pendant le portage (jeux v1 non portés lancés avec la distribution 1.x dans leur propre processus). **Retiré le 2026-12-12** (décision de l'utilisateur, tous les jeux portés) : module, lancement, écran « jeu 1.x en cours », suspension du tracker, `-PlegacyHome`/`-PlegacyJava`/`-PlegacyDistribution`. Le partage du dossier `~/GazePlay` avec la 1.x (réglages, profils, statistiques, données de jeu) est conservé
- ◐ SDK : images de l'utilisateur (`userImages`) ☑ ; reste le limiteur de partie (score / temps) de la v1, la priorité d'affichage des jeux, l'heure d'entrée dans `NodeGazeHandler` (jeux v1 qui lisent `GazeEvent.getTime()`)
- ◐ Mascotte **BlooBloop** ([ADR-0016](adr/0016-mascotte-bloobloop.md), acceptée) : moteur vectoriel `net.gazeplay.sdk.mascot` (15 émotions, 8 animations, palettes par rôle, pupilles bornées, décorative ou interactive par `bindGaze`), préférences `MASCOT_*` par profil, **BlooBloop Studio** ouvert depuis les réglages (branche `refonte/v2-bloobloop`, 2026-12-12). Reste : validation avec les enfants et accompagnants et sur matériel cible, puis intégration pilote dans un seul jeu — ◐ jeu pilote **« Attrape BlooBloop ! »** (`v2/games/catchbloobloop`, branche `refonte/game-catchbloobloop`, 2026-12-12) : nouveau jeu ACTION_REACTION (3 tailles), chatouille pendant la fixation, attrape, disparition puis réapparition loin avec une nouvelle émotion positive, armement après sortie du regard ; rôle `MascotRole.GAME_TARGET` du moteur, fonds cartoon jour/nuit, vol joyeux toutes les 3 attrapes ; salutation par le prénom à la première apparition (`greet`, non bloquante, interrompue par une attrape) ; reste l'avis du gardien eye-tracker, puis l'essai avec les enfants
- ◐ **« Chantons »** ([ADR-0017](adr/0017-chantons-videos-youtube.md), branche `refonte/v2-chantons`, 2026-12-12) : vignette en tête de l'accueil, écran de vidéos YouTube choisies au regard, ouvertes dans le navigateur par défaut ; désactivé par défaut, consentement par profil (`SING_ENABLED`), liste `SING_VIDEOS` éditée dans les Réglages, miniatures mises en cache dans `<profil>/data/chantons/`. lecture dans une page locale `127.0.0.1` qui intègre le lecteur `youtube-nocookie` (décision de l'utilisateur, l'erreur 153 du lecteur ouvert seul ayant été mesurée) ; correctifs de l'auditeur sécurité et du gardien eye-tracker appliqués (aucune ouverture sans le focus). Reste : essai Windows/macOS, avec Tobii et TD Control
- ◐ Migration i18n : `scripts/i18n/extract-from-csv.py` (par jeu, 21 langues) ; reste les textes communs de la plateforme

**Sortie** : v2-alpha installable sur 3 OS avec les 76 jeux (via pont, puis tous portés), profils et réglages v1 repris sans perte.

**Mesures v2 (2026-12-11, Linux, mode souris, `scripts/measure/startup.py`)** : fenêtre en **1,8 s** (v1 : 4,5 s), **302 Mo** au menu (v1 : 472 Mo), **308 Mo** en jeu (v1 : ≈ 950 Mo sur 2 JVM), bibliothèques de l'application **16 Mo**.

## Phase 4 — Portage des jeux (par vagues)

Chaque jeu : agent `game-porter` → `asset-optimizer` → revue (`java-reviewer`, `gaze-compat-guardian` si besoin). Orchestration : workflow `.claude/workflows/port-games.js`.

- ☑ Vague 0 — référence : `bubbles` (bulles colorées) ☑ ; `creampie` ☑ ; bulles portraits ☑ (`bubbles-portrait`, même module)
- ◐ Vague 1 — jeux simples à cibles : **portés et fusionnés** le 2026-12-11 (9 packages, 13 jeux) : ninja, egg (+ personnalisé), moles, shooter (biboules, robots), scratchcard et blocs (un module), divisor (+ lapins), dice, cups. Reste : relecture Java et regard de la vague, vérification à l'écran du rendu 3D de dice, arbitrage de la fenêtre de sélection de cups. Apports au SDK : `celebrate`, `endRound`, `randomFitting`, titre de l'écran de variantes par jeu, inscriptions au regard retirées du scope à la fermeture ; manques relevés : réglages de jauge (`PROGRESS_BAR_COLOR`/`SIZE`), musique de fond par jeu, limiteur, plusieurs catégories par jeu (fait : branche `refonte/v2-sdk`)
- ◐ Vague 2 — sélection / mémoire : **portés et fusionnés** le 2026-12-11 (10 packages, 23 jeux) : whereisit (9 sur 9 ; WhereIsIt personnalisé, resté sur le pont puis plus proposé à son retrait le 2026-12-12, porté ensuite : `whereisit-custom`, dossier `WHERE_IS_IT_DIR` repris), memory (6), magiccards, literacy, opinions, magicpotions, spotthedifferences, rockpaperscissors, colorblend, flowerofnumbers. Relue (Java : 2 majeurs corrigés, memory et cache d'images borné à 128 Mo ; regard : RISQUE non bloquant, écarts actés dans GAZE-COMPAT). Suites : canal clic pour l'aidant (colorblend), validation matérielle memory/whereisit (§4.4). Apports au SDK : réglages de jauge (`PROGRESS_BAR_COLOR`/`SIZE`), cache d'images borné par jeu. Manques relevés : dossiers utilisateur de WhereIsIt, état conservé entre manches. Comblés par la branche `refonte/v2-sdk` : bouton à jauge v1 (`ProgressButton`, 5 jeux), plusieurs catégories et ordre v1 du menu (`priority`, `absolutePriority`), groupes de variantes (onglets v1), `QUESTION_LENGTH`, `QUESTION_REASKED_ON_FAIL`, nom de l'utilisateur, `Translations.inAllLanguages`, clavier (`keyboard()`) et boucle de jeu (`scope().everyFrame`)
- ◐ Vague 3 — complexes : rushhour ☑, sprintFinish (en cours). **Portage mis en pause à 40 jeux le 2026-12-11** (décision utilisateur) pour avancer d'abord le reste de la v2 (installeurs, SDK, profils et réglages, stats) ; les 35 autres jeux restent jouables par le pont 1.x. Reprise ensuite : trainSwitches, space, TowerDefense, gazeRace, surviveAgainstRobots, labyrinth, colors, puis les jeux moyens et petits
- ☐ Vague 4 — évaluations (`gazeplayEval`, fusion avec `gazeplayEvalTest`), mode BERA
- ◐ SDK « Rebond » pour les 9 derniers jeux (branche `refonte/v2-sdk-extensions`, 2026-12-12) : canal du regard (`onGaze(node, ChannelGazeHandler)` : room, draw), données par profil (`storage()`, ADR-0014 proposée : biboulejump, space), nombre choisi avec la variante (`NumberedVariant` : trainSwitches), clic et sélecteurs de fichiers de l'aidant (`caregiver()` : colors, pianosight, colorblend), notes MIDI (`audio().note` : pianosight), pause de la musique de fond (`audio().pauseBackgroundMusic`, sans effet tant que la v2 ne joue pas de musique). Reste : validation du gardien (canal, clic), ADR-0014, besoins de gazeplayEval (voir GAME-SDK)
- ◐ SDK « Rebond », 2ᵉ vague (branche `refonte/v2-sdk-extensions-2`, 2026-12-12) pour colors et gazeplayEval : enregistrer et imprimer une image (`caregiver().saveImage` / `print`), couche modale pour le regard (`gaze().modal`), images gardées pour le profil et reprise en lecture seule de `COLORS_DEFAULT_IMAGE` (ADR-0014, ajout accepté), variantes des dossiers de l'utilisateur (`UserFolderVariant`, `variantFolder()`), lecture confinée de `FILE_DIR` (`userFiles`), rapport de résultats CSV sans identité (`report()`, ADR-0015 acceptée le 2026-12-12). Reste : réglages v1 des évaluations dans `Settings`, portage des deux jeux
- ☐ Suivi dans [PORTING-STATUS](PORTING-STATUS.md)

**Sortie** : `legacy-bridge` plus utilisé par aucun jeu — ☑ atteinte, module retiré le 2026-12-12.

## Phase 5 — Données, stats, replay

Format : [ADR-0011](adr/0011-format-des-statistiques.md) (acceptée).

- ☑ Format de stats v2 versionné + lecteur v1 : `platform/core` `net.gazeplay.core.stats`. À la fin de chaque partie, `GameSession` écrit, sur le fil `gazeplay-statistics` et de façon atomique, `<statistiques>/<legacyName ou id>/<date>/<horodatage>-session.json` (UTF-8, `"format":"gazeplay-stats","version":2`) : jeu, variante, graine, début et fin, taille de la zone, buts, erreurs (`GameStats.mistake()`), durées entre buts, positions `[t, x, y, canal]` du regard et de la souris sous-échantillonnées à 30 Hz par canal (`FxGazeService.record`, lecture seule). JSON maison (`JsonReader`/`JsonWriter`, aucune dépendance) : taille lue bornée (64 Mo), profondeur bornée, fichier corrompu ignoré. Les `-replayData.json` v1 sont lus en lecture seule (sous-échantillonnés à la lecture). Répertoire : `~/GazePlay/statistics` (profil par défaut, comme v1) en attendant les profils.
- ◐ Replay v2 + import v1 : l'écran de statistiques rejoue les positions enregistrées (v2 et v1) sur un fond neutre ; le rejeu du jeu lui-même à partir de la graine n'est pas fait.
- ☑ Export/suppression des données d'un profil (RGPD) : écran de statistiques (tuile « Statistiques » du menu, au clic seul) → export zip choisi par l'utilisateur, suppression avec confirmation ; v1 et v2.
- ◐ Confidentialité par profil ([ADR-0012](adr/0012-confidentialite-des-statistiques.md), proposée) : réglage `STATS_RECORDING` (trace complète par défaut, résumé sans positions, rien) et `STATS_RETENTION_DAYS` (illimitée par défaut, 30/90/365 jours, purge au démarrage des seuls `-session.json` v2), section « Statistiques » des réglages, mention du réglage en tête de l'écran Statistiques, avertissement avant chaque export. Reste : validation des défauts par l'utilisateur ; une 1.x installée à part et utilisée avec le même profil ne suit pas le réglage (pont retiré le 2026-12-12).
- ◐ Heatmaps reconstruites sur le nouveau modèle : calculées à l'affichage sur le fil des statistiques (regard, souris ou les deux), aucune image écrite. AOI et séquences de fixation : à faire.
- ☐ Statistiques par profil : brancher `StatsDirectory` sur le répertoire du profil choisi (fusion avec le travail sur les profils).

## Phase 6 — Durcissement et release v2.0

- ☐ Budgets perf vérifiés en CI (temps de lancement, mémoire, poids)
- ☐ Revue sécurité complète (`security-auditor`), revue accessibilité (contrastes, tailles, temps de fixation)
- ☐ Documentation contributeur : « créer un jeu en 15 minutes »
- ☑ Suppression de `legacy/`, de `legacy-bridge`, des modules morts — fait le 2026-12-12 (branche `refonte/remove-legacy-bridge-2`, décision de l'utilisateur, ADR-0010 « Retirée ») : module `platform/legacy-bridge`, `LegacyGames`/`LegacyRunner`, tuiles et écran des jeux 1.x, `FxGazeService.setTrackerSuspended`, options Gradle `legacyHome`/`legacyJava`/`legacyDistribution`, `scripts/legacy/` ; on **garde** le partage du dossier `GazePlay` avec la 1.x (réglages, profils, statistiques, données de jeu). Seul « WhereIsIt personnalisé » n'avait pas de jeu v2 : porté depuis (`whereisit-custom`, branche `refonte/game-whereisit-custom`). Mesuré (Linux x64, image `jpackageImage`) : −56 Ko (`legacy-bridge.jar`) et −13 Ko (`app.jar`), aucune dépendance tierce retirée (le pont n’utilisait que le SDK et SLF4J) ; image 204,5 Mo inchangée à 0,03 % près ; mémoire au menu inchangée (≈ 390 Mo RSS, dans le bruit). Le vrai gain : un installeur ne peut plus embarquer la distribution 1.x (≈ 680 Mo, JRE 17, Spring Boot 2.7), aucun sous-processus 1.x ni seconde connexion Stream Engine.
- ◐ ADR-0008 (historique git, option C) : depuis le 2026-12-12, `refonte/v2-socle` ne contient plus que la v2 (v1, site, annexes et CI v1 retirés ; la v1 reste sur `developMain`). Cette branche servira de base au nouveau dépôt et ne doit **jamais** être fusionnée dans `developMain`. Reste : créer le dépôt v2 à l'historique nettoyé.
- ☐ Release candidate → validation matérielle → v2.0

---

## Règles de conduite pendant la refonte

1. Une PR = un sujet, revue par `/revue` avant merge.
2. Jamais de changement de gameplay pendant un portage.
3. Toute PR touchant le regard : verdict `gaze-compat-guardian` dans la description.
4. Les décisions structurantes passent par un ADR.
5. Cette roadmap est mise à jour dans la PR qui fait avancer une case.
