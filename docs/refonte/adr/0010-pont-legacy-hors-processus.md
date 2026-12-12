# ADR-0010 — Le pont legacy lance la distribution 1.x dans son propre processus

- Statut : **Retirée** le 2026-12-12 (décision de l'utilisateur : tous les jeux v1 sont portés). Acceptée le 2026-12-12 comme pont transitoire ; voir « Retrait » en fin de document
- Remplacée par : les 77 jeux v2 (`v2/games/*`), lancés dans la JVM de Rebond ; le partage des données avec la 1.x est conservé
- Date : 2026-12-11
- Remplace : le point « legacy-bridge consomme les jars v1 » de l'ADR-0009 et le §6 de `GAME-SDK.md`

## Contexte

Les 72 jeux v1 pas encore portés doivent rester jouables depuis le shell v2 pendant toute la phase 4. Le plan initial consistait à exécuter les jeux v1 **dans la JVM v2**, en réimplémentant `IGameContext` au-dessus de `GameContext`. Ce plan pose plusieurs problèmes :

- **Interface à couvrir** : les jeux v1 dépendent de `gazeplay-commons` bien au-delà d'`IGameContext`. On compte 509 imports de `Stats`, plus `Configuration`, `GazeDeviceManager`, `SoundManager`, `Translator`, les limiteurs et la transition de victoire.
- **Dépendances** : il faudrait ajouter au classpath v2 Spring Boot 2.7, POI, Guava, gson, reflections, owner, video-recorder et mslinks, avec leurs CVE et leur poids (la distribution v1 pèse 680 Mo).
- **Eye-tracker** : il faudrait une seconde implémentation du regard v1 alimentée par la v2, alors que la règle n° 1 interdit toute régression sur ce point.

Or la v1 lance **déjà** chaque jeu dans une JVM séparée : `GameMenuController.createBuilder` exécute `GazePlayLauncher --game <nameCode> [--variant …] --user|--default-user`. Ce mode est éprouvé et livré.

## Décision

- **Lancement** : le shell v2 lance les jeux non portés avec la **distribution 1.x installée**, dans son propre processus. La commande est celle de l'enfant v1 (`-Djdk.gtk.version=2`, tas par défaut, `--user`/`--default-user`, `--game`, `--variant`) :
  - arguments passés sous forme de liste, sans shell ;
  - JRE 1.x obligatoire (`lib/jre`) ; une distribution qui n'en a pas est refusée, sauf en développement (`gazeplay.legacy.java`) ;
  - même `user.home`, donc mêmes réglages et mêmes statistiques que la v1.
- **Environnement de l'enfant, hérité par le jeu que lance la boîte de variantes 1.x** :
  - `JAVA_TOOL_OPTIONS` porte `user.home`, car la v1 relance le jeu avec `-Djdk.gtk.version=2` seulement ;
  - `_JAVA_OPTIONS`, `JAVA_TOOL_OPTIONS` et `JDK_JAVA_OPTIONS` hérités sont retirés ;
  - sous Windows, `LocalAppData` pointe vers `…\GazePlay\legacy-tobii`. La bibliothèque Tobii JNI y extrait ses DLL et les écrase à chaque JVM. La v2 les a chargées depuis le dossier par défaut, et Windows refuserait la copie : le jeu 1.x verrait un regard figé au centre (constat bloquant du gardien, corrigé).
- **Tracker** : en v1, seul le processus du jeu ouvrait le tracker, le menu ne le faisait pas. La v2 **suspend** donc sa lecture du tracker pendant un jeu 1.x et la reprend au retour. La bibliothèque JNI ne se déconnecte jamais : la connexion Stream Engine de la v2 reste ouverte, sans être lue. C'est à vérifier sur matériel.
- **Module `platform/legacy-bridge`** : il ne contient aucun code ni aucune dépendance v1. On y trouve :
  - le catalogue des jeux v1 (`legacy-games.tsv`, généré par `scripts/legacy/DumpLegacyCatalog.java`) ;
  - les noms des jeux dans les 21 langues, extraits du CSV v1 ;
  - la localisation de l'installation 1.x ;
  - la commande de lancement ;
  - le suivi de l'arborescence de processus (`LegacyProcessTree`).
- **Menu** : les jeux v1 apparaissent dans les catégories, avec leur vignette lue dans le jar 1.x. Un jeu dont le `legacyName` correspond à un jeu v2 n'y figure plus.
- **Pendant un jeu 1.x** : la fenêtre v2 affiche un écran **sans aucune cible de regard**, avec seulement un bouton « Arrêter ce jeu » au clic. La v2 reprend la main quand **tous** les processus lancés se sont terminés : la boîte de variantes 1.x lance le jeu dans un nouveau processus, puis se termine.
- **Emplacement de la distribution 1.x** : la propriété `gazeplay.legacy.home` (développement : `-PlegacyHome`), à défaut le dossier `legacy/` placé à côté des jars de l'application ; jamais un chemin relatif au répertoire courant. Sous POSIX, une distribution modifiable par un autre compte est refusée. Sans distribution, seuls les jeux portés sont proposés.
- **Arguments venus de la ligne de commande v2** : `--variant` n'est transmis que s'il a une forme écrite par la v1, avec les énumérations limitées à `net.gazeplay.games.*` (la v1 initialise la classe nommée). `--user` n'est transmis que s'il s'agit d'un simple nom de profil.

## Conséquences

+ **Compatibilité eye-tracker** : un jeu non porté s'exécute avec exactement le code v1, regard compris. C'est le comportement de la v1, qui lançait déjà une JVM par jeu.
+ **Isolation** : la v2 n'embarque aucune dépendance v1. Le module disparaîtra avec le dernier portage.
+ **Coût** : une journée de travail, au lieu de plusieurs semaines pour réimplémenter `IGameContext`.
− **Poids** : tant que des jeux restent à porter, l'installation comprend la distribution 1.x (≈ 680 Mo, en baisse à chaque vague) en plus de la v2. Le packaging (phase 2/5) doit la placer dans `legacy/`.
− **Mémoire** : pendant un jeu 1.x, deux JVM tournent, comme en v1 (≈ 950 Mo).
− **Expérience** : la boîte de variantes d'un jeu 1.x est celle de la v1, sélectionnable au clic seulement.
− **Deux clients Stream Engine** : la connexion de la v2 reste ouverte pendant le jeu 1.x. La v1 n'avait jamais ce cas, il est à valider sur Tobii 4C/5 sous Windows et sous Linux.
− **Arrêt** : « Arrêter ce jeu » envoie SIGTERM sous POSIX ; sous Windows, c'est `TerminateProcess`, qui perd les statistiques de la partie en cours. Un arrêt forcé suit après 5 s. Seuls les processus Java de la distribution sont suivis et arrêtés, pas un navigateur ouvert par un jeu.
− **Échecs non signalés** : le plantage du jeu lancé par la boîte de variantes n'est pas signalé, car seul le code de sortie du premier processus est connu.
− **Intégrité au packaging** (audit de sécurité, à faire avec l'installeur) : récupérer la distribution 1.x par HTTPS avec un SHA-256 vérifié, générer un manifeste des fichiers de `legacy/` et le vérifier avant chaque lancement, signer et notariser les binaires imbriqués (`lib/jre`). La distribution 1.x embarque un JRE 17 et Spring Boot 2.7 : leurs CVE pèsent tant qu'elle est livrée.
− **Tests** : l'écran d'attente et l'enchaînement complet ont été vérifiés à la main sous Linux (Xephyr). Les tests automatiques couvrent le catalogue, la commande et l'arborescence de processus. **Windows et macOS restent à vérifier sur une vraie installation.**

## Retrait (2026-12-12, décision de l'utilisateur)

Tous les jeux v1 sont portés : 76 jeux v1 ont leur jeu v2 (`legacyName`), plus le nouveau jeu « Attrape BlooBloop ! », soit 77 jeux v2. Le pont est retiré :

- module `platform/legacy-bridge` (catalogue `legacy-games.tsv`, `LegacyInstallation`, `LegacyLaunch`, `LegacyManifest`, `LegacyProcessTree`) et script `scripts/legacy/DumpLegacyCatalog.java` ;
- dans `app` : `LegacyGames`, `LegacyRunner`, les tuiles des jeux 1.x, l'écran « jeu 1.x en cours », la propriété `gazeplay.legacy.home` et la recherche de `legacy/` à côté des jars ;
- dans `core` : `FxGazeService.setTrackerSuspended` (suspension du tracker pendant un jeu 1.x) et les textes `legacy.*` ;
- au build : `-PlegacyHome`, `-PlegacyJava`, `-PlegacyDistribution` (copie d'une distribution 1.x dans `legacy/` de l'image, manifeste `legacy.sha256`).

**Gardé** : tout ce qui permet à la 1.x et à Rebond de cohabiter sur la même machine — lecture et écriture de `~/GazePlay/GazePlay.properties` (`LegacySettingsReader`, `SettingsWriter`), profils v1 (`profiles/<nom>/`), statistiques v1 lues en lecture seule (`-replayData.json`, `loadV1Statistics`), images et données v1 reprises en lecture seule (`loadV1Image`, `COLORS_DEFAULT_IMAGE`, meilleurs scores), `--game <nom v1>` (le `legacyName` désigne le jeu v2), dossier d'extraction Tobii distinct de celui de la JNI v1.

**Conséquences** :

+ plus aucun sous-processus lancé par Rebond pour les jeux ; plus de second client Stream Engine ni de suspension du tracker ; plus de JRE 17 ni de Spring Boot 2.7 embarqués dans un installeur ;
+ les installeurs ne peuvent plus contenir la distribution 1.x (≈ 680 Mo quand elle était fournie par `-PlegacyDistribution`) ;
− « WhereIsIt personnalisé » (`WhereIsIt`, dossier `WHERE_IS_IT_DIR`) n'avait pas de jeu v2 au retrait du pont : il n'était plus proposé et `--game WhereIsIt` affichait « WhereIsIt ? » et le menu. **Porté depuis** (branche `refonte/game-whereisit-custom`, jeu `whereisit-custom`, `legacyName` `WhereIsIt`) : `--game WhereIsIt` lance ce jeu ; le dossier v1 `WHERE_IS_IT_DIR` du profil est lu en lecture seule (`UserFolderVariant.legacyFolderSetting`, `GameContext.variantFiles`), à côté des dossiers de `<FILE_DIR>/whereisit/`. Plus aucun jeu v1 ne demande la 1.x.
