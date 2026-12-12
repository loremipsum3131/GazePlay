---
name: build
description: Compiler, tester et packager GazePlay pour Windows, Linux ou macOS (image applicative jlink/jpackage, installeurs .msi/.exe, .deb/.rpm/AppImage, .dmg/.pkg), localement ou via la CI. À utiliser pour « build », « package », « installeur », « release », « ça compile ? », ou pour diagnostiquer un échec de build.
---

# Build GazePlay

## 0. Détecter le contexte

```bash
java -version            # JDK attendu : voir gradle/libs.versions.toml (clé `java`)
./gradlew --version
git rev-parse --abbrev-ref HEAD
```

- Cette branche ne contient que la v2 (`v2/`). Le build v1 (Groovy, modules `gazeplay-*`) vit sur `developMain` : pour lui, `git worktree add .v1 developMain` puis `cd .v1`.
- `jpackage` ne fait pas de cross-compilation : **on ne produit l'installeur d'un OS que sur cet OS** (ou en CI dans la matrice).

## 1 bis. Build v2 (dossier `v2/`, ADR-0009)

```bash
cd v2
./gradlew check                                   # strict : -Werror, Error Prone, Spotless, tests, JaCoCo
./gradlew spotlessApply                           # corrige le formatage signalé par check
./gradlew :platform:gaze-api:test --tests '*Dwell*'
./gradlew --refresh-dependencies --write-verification-metadata sha256 check help   # après un changement de dépendance
```
Tests JavaFX : tâche `fxTest` (dans `check`), affichage requis — `xvfb-run` en CI, `Xephyr :57 … &` + `DISPLAY=:57` en local. Lancer l'app sans toucher au vrai `~/GazePlay` : `./gradlew :app:run -PgazeplayHome=/tmp/gp-home --args="--windowed"`.
Après un changement de dépendance JavaFX : `python3 -I scripts/build/add-platform-checksums.py v2/gradle/verification-metadata.xml` (ajoute les jars Windows/macOS/ARM, sinon la CI de ces OS échoue).
Le JDK 25 est téléchargé automatiquement par Gradle (foojay) s'il n'est pas installé. Une erreur « Dependency verification failed » signifie qu'une dépendance n'est pas dans `gradle/verification-metadata.xml` : la régénérer **seulement** si le changement de dépendance est voulu, et relire le diff.

## 1. Boucle de développement (tous OS)

| But | Commande |
|---|---|
| Compiler | `./gradlew assemble` |
| Tests unitaires + qualité | `./gradlew check` |
| Un seul module | `./gradlew :games:bubbles:check` |
| Lancer l'app (souris) | `./gradlew :app:run` |
| Lancer un jeu directement | `./gradlew :app:run --args="--game bubbles --variant DEFAULT"` |
| Lancer avec Tobii | `./gradlew :app:run --args="--tracker tobii"` (Windows/Linux x64) |
| Rapport dépendances | `./gradlew :app:dependencies --configuration runtimeClasspath` |

Build v1 (dans `.v1/`, worktree de `developMain`) : `./gradlew compileJava -x spotbugsMain`, lancement `./gradlew run`.

## 2. Packaging par OS

Tâches fournies par le convention plugin `gazeplay.packaging` (module `app`) :

| Tâche | Résultat |
|---|---|
| `./gradlew :app:jlinkRuntime` | runtime Java minimal (`app/build/jlink`) |
| `./gradlew :app:jpackageImage` | application autonome non installable (`app/build/jpackage/GazePlay[.app]`) |
| `./gradlew :app:jpackageInstaller` | installeur natif de l'OS courant |
| `./gradlew :app:distArchive` | archive portable `.zip` (Windows) / `.tar.gz` (Linux, macOS) |

### Windows (x64)

- Prérequis : JDK (voir catalogue) + **WiX Toolset v3** dans le PATH pour `.msi` (jpackage ≤ 23) ou WiX v4+/v5 selon la version du JDK.
- `gradlew.bat :app:jpackageInstaller -PinstallerType=msi` (ou `exe`).
- Natifs Tobii : `tobii_stream_engine.dll` (x64) embarqué dans `app/lib/native/windows-x64/`. Le support x86 (32 bits) est abandonné (décision ADR-0005) — à confirmer avant release.
- Signature : `signtool sign /fd SHA256 /tr <horodatage HTTPS> /td SHA256 …` en CI uniquement (secrets).

### Linux (x64)

- Prérequis : `fakeroot`, `dpkg-dev` (pour `.deb`), `rpm` (pour `.rpm`).
- `./gradlew :app:jpackageInstaller -PinstallerType=deb` (ou `rpm`) ; `./gradlew :app:appImage` pour AppImage.
- Natifs Tobii : `libtobii_stream_engine.so` embarqué ; les règles udev / le service Tobii sont installés par le script post-install documenté dans `docs/refonte/GAZE-COMPAT.md` — **jamais** de `chmod 777`.
- Variable utile en VM sans GPU : `-Dprism.order=sw`.

### macOS (arm64 et x64)

- Prérequis : Xcode Command Line Tools.
- `./gradlew :app:jpackageInstaller -PinstallerType=dmg`.
- **Pas de natif Tobii Stream Engine sur macOS** : seul le mode souris est disponible (fonctionne avec les logiciels qui pilotent le curseur). Ne jamais présenter l'option Tobii sur macOS.
- Signature + notarisation en CI : `codesign --deep --options runtime`, `xcrun notarytool submit --wait`, `xcrun stapler staple`.

### ARM Linux (Raspberry Pi)

Non prioritaire. Archive portable avec runtime jlink ARM produite sur runner `ubuntu-24.04-arm`. Pas de Tobii.

## 3. CI (GitHub Actions)

- `.github/workflows/ci.yml` : `check` sur la matrice Windows/Linux/macOS à chaque PR.
- `.github/workflows/release.yml` : sur tag `v*`, construit les installeurs dans la matrice, signe, calcule les SHA-256, publie la release (brouillon).
- Pour diagnostiquer un échec CI : `gh run list --limit 5`, `gh run view <id> --log-failed`.

## 4. Vérifications avant de déclarer un build « bon »

1. `./gradlew check` vert.
2. L'image `jpackageImage` démarre, affiche le menu, lance au moins un jeu en mode souris et revient au menu.
3. Taille de l'artefact notée (objectif : voir ROADMAP, indicateurs).
4. Si la chaîne du regard ou les natifs ont changé : passer par l'agent `gaze-compat-guardian`.

## 5. Pannes fréquentes

| Symptôme | Cause probable |
|---|---|
| `Graphics Device initialization failed` | pas d'affichage : utiliser `xvfb-run` en CI ou `-Dprism.order=sw` |
| `UnsatisfiedLinkError tobii_…` | natif absent/mauvaise arch ; vérifier `lib/native/<os>-<arch>` |
| Tobii renvoie toujours le centre de l'écran | ancienne lib JNI : erreur avalée qui renvoie `{0.5,0.5}` — voir les logs `gaze.tobii` |
| jpackage : `WiX not found` | installer WiX et l'ajouter au PATH |
| Vidéo/son absent sur Linux | plugin libav de JavaFX manquant dans le runtime jlink |
