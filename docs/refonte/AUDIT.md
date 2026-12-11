# Audit de l'existant — GazePlay 1.11.9-SNAPSHOT

> Date : 2026-12-11 · Branche analysée : `developMain` (`d40475566`)
> Méthode : lecture du code, mesures sur le dépôt, compilation et tests de référence avec JDK 17.
>
> **Correctif du 2026-12-11** : la première version de cet audit indiquait à tort une compilation réussie (le code de sortie lu était celui de `tail`, pas celui de Gradle). En réalité **le build v1 échouait sur une machine propre** : `com.theeyetribe:eyetribe-java:0.9.77` n'est plus publié nulle part depuis la fermeture de JCenter. Corrigé en phase 0 en vendorisant le SDK (`third-party/eyetribe-java`).

## 1. Chiffres clés

| Indicateur | Valeur |
|---|---|
| Code Java (main) | 696 fichiers, ~76 000 lignes |
| Jeux | 53 packages, **76** `GameSpecSource` (un package peut exposer plusieurs jeux) |
| Ressources `src/main/resources` | **393 Mo** (jpg 190 Mo, png 88 Mo, gif 40 Mo, wav 27,5 Mo, mp3 27 Mo) |
| Dépôt git | **1,22 Gio**, 5 407 commits (JRE et logs commités par le passé) |
| Tests | 56 fichiers de test, dont **6** pour 452 fichiers de jeux |
| Langues | 21 (CSV unique de 537 lignes) |

## 2. Eye-tracking (point critique)

- Interface `GazeDeviceManager` + `AbstractGazeDeviceManager` (`gazeplay-commons/.../gaze/devicemanager`). Fabrique selon `EYE_TRACKER=mouse_control|tobii|eyetribe`.
- **Tobii** : lib JNI `com.github.GazePlay:TobiiStreamEngineForJava:5.0` (jitpack, 2020). Natifs embarqués Windows x64/x86 et Linux x64 ; **aucun natif macOS**. `Tobii.gazePosition()` renvoie des ratios 0..1 ; **toute erreur est avalée et renvoie `{0.5, 0.5}`** (tracker « figé au centre » sans alerte).
- Échantillonnage par **polling toutes les 10 ms** dans un thread dédié, puis `Platform.runLater` par échantillon, puis un `Platform.runLater` **par nœud et par événement** → saturation potentielle du thread JavaFX.
- Test d'appartenance par `screenToLocal` + `contains` sur **chaque nœud enregistré**, à chaque échantillon (O(n) nœuds × 100 Hz).
- Les nœuds enregistrés ne sont libérés qu'à la sortie du jeu (`clear()`), les maps grossissent entre les manches.
- `EyeTribe` : matériel abandonné par le fabricant (2016), 1 fichier.
- Mode souris : les jeux écoutent à la fois `MouseEvent` et `GazeEvent` (132 enregistrements `GazeEvent.ANY`/`MouseEvent.ANY` dans les jeux) — double code à chaque cible.
- Pilotes Linux téléchargés depuis une release GitHub (v4.0) **sans checksum**, alors que la lib est en v5.0.

## 3. Architecture

- **Chaque jeu est lancé dans une nouvelle JVM** (`GameMenuController.chooseAndStartNewGameProcess`) : redémarrage Spring Boot + JavaFX + Tobii à chaque partie, `Thread.sleep(6000)` arbitraire, manipulation du scene graph hors thread FX. C'est vraisemblablement un contournement des fuites mémoire.
- **Spring Boot** utilisé uniquement comme conteneur d'injection (20 fichiers) + `ApplicationContext` statique (service locator). Coût : démarrage, poids, complexité.
- Découverte des jeux : tâche Gradle qui **scanne les noms de fichiers contenant `SpecSource`** → `games-catalog.txt` → `Class.forName`. Mode « bera » via champ statique mutable.
- **Ajouter un jeu impose de modifier le cœur** : `ThumbnailImage` (map en dur), `multilinguism.csv` (fichier global), `GameVariantDialog` (**62 `if` sur des noms de jeux**), `StatsContext`, `ReplayingGameFromJson` (liste en dur).
- Contrat de jeu verbeux : `GameSpecSource` + `IGameLauncher` (4 méthodes dont une à 8 paramètres) + sous-classe `Stats` (souvent juste un nom) + générateur de variantes. ~20 % de boilerplate sur un jeu simple ; 26 fichiers de plomberie pour `whereisit`.
- Variantes sérialisées en `toString()` et reparsées par un `switch` manuel ; chemin `"\\evals\\"` codé pour Windows.
- Classes monstres : `RushHour` 2 540 l., `ConfigurationContext` 1 702 l., `Stats` 1 068 l., `Configuration` 755 l.

## 4. Mémoire et performance

- 52 `dispose()` dont **12 vides** ; la plupart se limitent à `getChildren().clear()`. Aucun arrêt générique des animations.
- 22 `AnimationTimer` ; plusieurs jamais arrêtés (`RockPaperScissorsGame`, `SpaceGame` hors mort, `SprintFinish:904` recréé à chaque manche).
- **79 `addListener` pour 1 `removeListener`** dans les jeux ; certains sur la `Scene`/`Stage` partagés (`Connect4`, `RushHour`).
- **347 `new Image(...)`** dans les jeux, sans cache commun ; chargements en boucle (`Follow.java:347`).
- `MediaPlayer` créé par effet sonore, **jamais `dispose()`**.
- Thread brut par capture d'écran (`Stats.java:1056`).
- Ressources surdimensionnées : `back.gif` **38 Mo**, fonds 6 300×4 500 px, vignettes de menu jusqu'à 3,6 Mo, 95 images > 2 000 px (71 Mo), 69 WAV (27,5 Mo), **15,4 Mo de doublons** exacts.

## 5. Build, dépendances, livraison

- Gradle 7.3.3, Groovy, Java 17, JavaFX 17.0.2, plugin javafx 0.0.8.
- Dépôts `jcenter()` (fermé), `mavenLocal()`, `raw.github.com`, jitpack.
- Versions en conflit : gson 2.8.1/2.9.0, logback 1.2.1/1.2.11, jave 2.5.0/3.3.1, JUnit 4 + 5, Mockito `3.12.+`.
- Dépendances **inutilisées** : `jmf`, `screen-recorder`, `video-recorder-core`, `tobby-transactional-outbox` (×8 modules), `servlet-api`, `rxtx` (hors side-projects). `jave-all-deps` embarque ffmpeg pour toutes les plateformes. `poi-ooxml` 4.0.0 (ancien) pour un seul fichier.
- JRE complets téléchargés (Azul Zulu) **sans vérification de checksum** ; installeurs Windows via Docker InnoSetup non épinglé ; **installeurs non signés** ; 6 blocs InnoSetup copiés-collés.
- **`chmod -R 777` sur le dossier `lib` à chaque lancement** (scripts `.sh`) et en CI.
- CI : actions non épinglées, Node 16, release sur chaque push `master`, tag calculé par grep sur l'API GitHub. PMD `ignoreFailures = true`.

## 5 bis. Tests existants (mesure du 2026-12-11, JDK 17, Linux)

| Module | Tests | Échecs | Cause dominante |
|---|---:|---:|---|
| gazeplay-games | 47 | 32 | `NoSuchMethodError JsonParser.parseString` : le module déclarait gson **2.8.1** alors que le code requiert ≥ 2.8.6 (24 cas) ; mocks Mockito/JMockit incompatibles |
| gazeplay-commons | 134 | 12 | tests dépendant de la machine d'un développeur (`/Users/admin/...`) ou **lisant la vraie configuration `~/GazePlay` de l'utilisateur** |
| gazeplay-games-commons | 18 | 5 | données de test invalides (`gameThumbnail` null) |
| gazeplay-core | — | — | **blocage** : `OutOfMemoryError` (3 Go de heap) dans les tests TestFX, la tâche ne se termine jamais |

Conclusion : la suite de tests v1 n'est pas un filet de sécurité fiable ; la CI historique n'exécutait d'ailleurs que SpotBugs. La v2 repart sur des tests isolés (aucun accès au dossier utilisateur réel) et exécutés en CI sur les 3 OS.

## 6. Sécurité

| Gravité | Constat |
|---|---|
| Élevé | `chmod -R 777` sur les binaires installés (élévation locale possible sur poste partagé) |
| Élevé | JRE, pilotes et natifs téléchargés sans vérification d'intégrité ; installeurs non signés |
| Moyen | `Runtime.exec(String)` avec concaténation de chemin (`StatsContext:650`, `ConfigurationContext:974`) — et la variante Linux `"cmd xdg-open,"` est de plus erronée |
| Moyen | WebView chargeant du contenu distant (popup d'actualités) dans l'application |
| Moyen | Dépôts non fiables / fermés, versions dynamiques, pas de verrouillage des dépendances |
| Info | Statistiques de regard d'enfants stockées en clair dans `~/GazePlay` : données potentiellement sensibles (RGPD) |

## 7. Dette annexe

- `gazeplay-api` (vide), `gazeplay-side-projects` (expérimentations Arduino/EyeTribe), `gazeplay-melordi` et `gazeplay-picto-pick` (déclarés en dépendance mais **non référencés**), `old-website` (24 Mo), `lib/RXTXcomm.jar`.
- 17 `System.out`, 24 `printStackTrace`, catch vides, threads bruts touchant le thread FX.

## 8. Ce qui est sain et à conserver

- Le **modèle d'événements de regard** (`GAZE_ENTERED/MOVED/EXITED`) et la notion de temps de fixation : bonne abstraction, à garder sémantiquement.
- Le catalogue de jeux (76) et ses ressources : c'est la valeur du produit.
- Les traductions (21 langues).
- Les profils utilisateurs et statistiques (format à migrer, pas à jeter).
