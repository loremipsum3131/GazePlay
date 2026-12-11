# GazePlay — instructions pour Claude

GazePlay est une suite de **76 jeux éducatifs pilotés par le regard** (eye-tracker Tobii, souris/curseur piloté, EyeTribe), destinée à des enfants et adultes en situation de polyhandicap. Application desktop Java/JavaFX, distribuée en installeurs Windows, Linux et macOS. Licence GPL-3.0.

**Une refonte complète (v2) est en cours.** Avant toute tâche non triviale, lis `docs/refonte/ROADMAP.md` pour savoir dans quelle phase on se trouve ; le skill `roadmap` fait ce point.

| Document | Contenu |
|---|---|
| `docs/refonte/AUDIT.md` | état des lieux chiffré de la v1 |
| `docs/refonte/ARCHITECTURE.md` | architecture cible, règles de dépendance entre modules |
| `docs/refonte/GAME-SDK.md` | contrat du SDK de jeu v2 |
| `docs/refonte/GAZE-COMPAT.md` | **contrat de compatibilité eye-tracker** |
| `docs/refonte/adr/` | décisions d'architecture |
| `docs/refonte/PORTING-STATUS.md` | avancement du portage jeu par jeu |

## Règle n° 1 — compatibilité eye-tracker

Aucun changement ne doit casser un dispositif qui fonctionne en v1 : **Tobii Stream Engine (Windows x64, Linux x64)**, **mode souris** (aussi utilisé par les logiciels qui pilotent le curseur), EyeTribe tant qu'il n'est pas officiellement retiré. Toute modification de la chaîne du regard, des natifs, de la config `EYE_TRACKER` ou du lancement des jeux passe par l'agent `gaze-compat-guardian` (ou le skill `gaze-check`) et son verdict figure dans la PR. Pas de natif Tobii sur macOS : y masquer l'option, jamais planter.

## État du code

- **v1 (actuel)** : modules Gradle Groovy `gazeplay-*` (Java 17, JavaFX 17, Gradle 7.3.3, Spring Boot pour l'injection). Compile avec `./gradlew compileJava -x spotbugsMain`. Lancement : `./gradlew run`.
  - `gazeplay-commons` : config, regard (`commons/gaze/devicemanager`), stats, utilitaires.
  - `gazeplay-games-commons` : contrat de jeu v1 (`GameSpecSource`, `IGameLauncher`, `IGameContext`, variantes).
  - `gazeplay-core` : application (menu, réglages, stats, lancement), catalogue généré au build.
  - `gazeplay-games` : les jeux (`net.gazeplay.games.<jeu>`), ressources dans `src/main/resources/data/<jeu>`.
  - `gazeplay-melordi`, `gazeplay-picto-pick`, `gazeplay-side-projects`, `gazeplay-api`, `old-website` : annexes ou morts (voir AUDIT §7).
- **v2 (en construction)** : build Gradle **autonome dans `v2/`** (ADR-0009) — Gradle 9.9.4, Kotlin DSL, Java 25 (toolchain auto-provisionnée), `v2/build-logic/` (conventions), `v2/gradle/libs.versions.toml`, `v2/platform/*`, puis `v2/app/`, `v2/games/<id>/`. Toutes les commandes v2 se lancent depuis `v2/`. Vérifie ce qui existe réellement (`ls v2 v2/platform`) avant d'agir.

## Commandes

Voir le skill `build` pour le détail par OS. Essentiel :

```bash
cd v2 && ./gradlew check                # v2 : compilation stricte (-Werror, Error Prone), test + fxTest, Spotless, JaCoCo
cd v2 && ./gradlew :app:run -PgazeplayHome=/tmp/gp-home --args="--windowed --game bubbles"   # jamais le vrai ~/GazePlay
cd v2 && ./gradlew :app:run -PgazeplayHome=/tmp/gp-home -PlegacyHome=<distribution 1.x> --args="--windowed"   # + jeux v1 non portés (ADR-0010)
./gradlew compileJava -x spotbugsMain   # v1 (racine) ; tests v1 : échecs connus, voir AUDIT §5 bis
./gradlew :<module>:test --tests '*Nom*'
./gradlew run                           # v1 ; en v2 : ./gradlew :app:run --args="--game <id>"
python3 -I scripts/assets/audit.py <dossier> --repo .   # audit de poids des ressources
```

Tests UI JavaFX (v2) : JavaFX 25 n'a **pas** de plateforme headless. Les tests `@Tag("fx")` tournent dans la tâche `fxTest` et exigent un affichage : `xvfb-run` en CI ; en local, préférer un écran imbriqué (`Xephyr :57 -screen 1600x1000 -ac -br -noreset &` puis `DISPLAY=:57 ./gradlew check`) pour ne pas ouvrir de fenêtres sur le bureau de l'utilisateur.

## Règles de code (s'appliquent à tout nouveau code et à tout code touché)

- **Langue** : code, identifiants, Javadoc et messages de commit en anglais (projet open source international) ; documentation de refonte (`docs/refonte/`) en français.
- **Thread JavaFX** : aucun accès au scene graph hors thread FX ; aucun I/O, `sleep` ou décodage lourd sur le thread FX ; pas de `new Thread` brut (utiliser un `ExecutorService` géré et libéré).
- **Cycle de vie** : tout listener, animation, minuterie, `MediaPlayer`, cible de regard créé par un jeu est enregistré dans le `GameScope` (v2) ou explicitement libéré dans `dispose()` (v1). Pas d'état `static` mutable.
- **Ressources** : jamais de `new Image(...)` dans un jeu v2 (passer par `ctx.assets()`) ; formats compatibles JavaFX uniquement (PNG/JPEG/GIF, MP3/M4A/WAV) ; budgets de poids de l'agent `asset-optimizer` (ADR-0007).
- **Jeux v2** : un jeu ne dépend que de `platform/sdk` ; aucun code spécifique à un jeu dans `app` ou `platform` (fini les `if (nameCode.equals(...))`).
- **Erreurs** : pas de `catch` vide, pas de `printStackTrace`, pas de `System.out` → SLF4J. Un tracker absent ou défaillant se signale à l'utilisateur, ne fait pas planter l'application.
- **Sécurité** : `ProcessBuilder` avec liste d'arguments (jamais `Runtime.exec(String)`), `Desktop.open` pour ouvrir un dossier, chemins normalisés et confinés au dossier GazePlay, pas de `chmod 777`, tout téléchargement au build vérifié par SHA-256, versions de dépendances figées (pas de `+`), pas de `jcenter`/`mavenLocal`. Les statistiques de regard sont des données personnelles sensibles : rien ne sort de la machine sans consentement.
- **Tests** : toute logique pure nouvelle ou modifiée est testée (JUnit 6, AssertJ) ; JUnit 4 et JMockit ne sont plus utilisés dans le nouveau code. Les tests ne lisent ni n'écrivent jamais le vrai `~/GazePlay` (`user.home` est redirigé par le build ; ne pas contourner).
- **Dépendances v2** : versions uniquement dans `v2/gradle/libs.versions.toml` ; après tout ajout ou mise à jour, régénérer `v2/gradle/verification-metadata.xml` (`./gradlew --refresh-dependencies --write-verification-metadata sha256 check help`) et **relire le diff** de ce fichier avant de committer.
- **Données utilisateur** : `~/GazePlay/` (config `GazePlay.properties`, `profiles/`, statistiques) doit rester lisible par chaque nouvelle version ; toute migration est automatique, sauvegardée (`.bak`) et testée.

## Méthode de travail

- Branches `refonte/<sujet>` depuis `developMain` ; une PR = un sujet ; ne jamais committer directement sur `developMain`/`master`.
- Commits : `<portée>: <impératif>` — portées : `gaze`, `sdk`, `core`, `app`, `game(<id>)`, `build`, `ci`, `assets`, `docs`, `legacy`.
- Relectures en parallèle : les agents relecteurs ne lancent jamais Gradle dans le dossier de travail (copie temporaire) — deux builds simultanés dans `v2/` se corrompent.
- Avant de proposer une PR : skill `revue`. Pour une PR critique ou une release : workflow `.claude/workflows/review-changes.js` (seulement si l'utilisateur demande l'orchestration multi-agents).
- Portage d'un jeu : skill `port-game` (agent `game-porter`). Nouveau jeu : skill `new-game`. Poids : skill `optimize-assets`.
- Une décision structurante ou irréversible (historique git, abandon d'une plateforme ou d'un tracker, changement de format de données) = un ADR « Proposée » + **validation explicite de l'utilisateur**. Ne jamais réécrire l'historique git, pousser en force ou publier une release sans accord explicite.
- Mettre à jour `ROADMAP.md` / `PORTING-STATUS.md` dans la PR qui fait avancer une case.

## Outillage Claude du projet (`.claude/`)

| Type | Nom | Usage |
|---|---|---|
| Agent | `gaze-compat-guardian` | verdict de non-régression eye-tracker (lecture seule) |
| Agent | `java-reviewer` | revue Java/JavaFX : bugs, thread FX, fuites (lecture seule) |
| Agent | `security-auditor` | sécurité : supply chain, CI, natifs, fichiers, données (lecture seule) |
| Agent | `build-engineer` | Gradle, jlink/jpackage, CI multi-OS, signature |
| Agent | `game-porter` | portage d'un jeu v1 → SDK v2 |
| Agent | `asset-optimizer` | réduction du poids des ressources |
| Skill | `roadmap` · `build` · `revue` · `gaze-check` · `new-game` · `port-game` · `optimize-assets` | voir chaque `SKILL.md` |
| Workflow | `review-changes` · `port-games` | orchestrations multi-agents (sur demande explicite) |
