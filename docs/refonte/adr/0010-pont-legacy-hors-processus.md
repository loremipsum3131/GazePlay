# ADR-0010 — Le pont legacy lance la distribution 1.x dans son propre processus

- Statut : **Proposée** (implémentée sur `refonte/v2-socle`, en attente de validation)
- Date : 2026-12-11
- Remplace : le point « legacy-bridge consomme les jars v1 » de l'ADR-0009 et le §6 de `GAME-SDK.md`

## Contexte

Les 72 jeux v1 pas encore portés doivent rester jouables depuis le shell v2 pendant toute la phase 4. Le plan initial consistait à exécuter les jeux v1 **dans la JVM v2**, en réimplémentant `IGameContext` au-dessus de `GameContext`. Ce plan pose plusieurs problèmes :

- **Interface à couvrir** : les jeux v1 dépendent de `gazeplay-commons` bien au-delà d'`IGameContext`. On compte 509 imports de `Stats`, plus `Configuration`, `GazeDeviceManager`, `SoundManager`, `Translator`, les limiteurs et la transition de victoire.
- **Dépendances** : il faudrait ajouter au classpath v2 Spring Boot 2.7, POI, Guava, gson, reflections, owner, video-recorder et mslinks, avec leurs CVE et leur poids (la distribution v1 pèse 680 Mo).
- **Eye-tracker** : il faudrait une seconde implémentation du regard v1 alimentée par la v2, alors que la règle n° 1 interdit toute régression sur ce point.

Or la v1 lance **déjà** chaque jeu dans une JVM séparée : `GameMenuController.createBuilder` exécute `GazePlayLauncher --game <nameCode> [--variant …] --user|--default-user`. Ce mode est éprouvé et livré.

## Décision

- **Lancement** : le shell v2 lance les jeux non portés avec la **distribution 1.x installée**, dans son propre processus. La commande est celle de la v1 :
  - arguments passés sous forme de liste, sans shell ;
  - JRE 1.x (`lib/jre`) s'il est présent, sinon celui de la v2 ;
  - même `user.home`, donc mêmes réglages et mêmes statistiques que la v1.
- **Module `platform/legacy-bridge`** : il ne contient aucun code ni aucune dépendance v1. On y trouve :
  - le catalogue des jeux v1 (`legacy-games.tsv`, généré par `scripts/legacy/DumpLegacyCatalog.java`) ;
  - les noms des jeux dans les 21 langues, extraits du CSV v1 ;
  - la localisation de l'installation 1.x ;
  - la commande de lancement ;
  - le suivi de l'arborescence de processus (`LegacyProcessTree`).
- **Menu** : les jeux v1 apparaissent dans les catégories, avec leur vignette lue dans le jar 1.x. Un jeu dont le `legacyName` correspond à un jeu v2 n'y figure plus.
- **Pendant un jeu 1.x** : la fenêtre v2 affiche un écran **sans aucune cible de regard**, avec seulement un bouton « Arrêter ce jeu » au clic. La v2 reprend la main quand **tous** les processus lancés se sont terminés : la boîte de variantes 1.x lance le jeu dans un nouveau processus, puis se termine.
- **Emplacement de la distribution 1.x** : `--legacy-home`, à défaut la propriété `gazeplay.legacy.home`, à défaut le dossier `legacy/` placé à côté des jars de l'application. Sans distribution, seuls les jeux portés sont proposés.

## Conséquences

+ **Compatibilité eye-tracker** : un jeu non porté s'exécute avec exactement le code v1, regard compris. C'est le comportement de la v1, qui lançait déjà une JVM par jeu.
+ **Isolation** : la v2 n'embarque aucune dépendance v1. Le module disparaîtra avec le dernier portage.
+ **Coût** : une journée de travail, au lieu de plusieurs semaines pour réimplémenter `IGameContext`.
− **Poids** : tant que des jeux restent à porter, l'installation comprend la distribution 1.x (≈ 680 Mo, en baisse à chaque vague) en plus de la v2. Le packaging (phase 2/5) doit la placer dans `legacy/`.
− **Mémoire** : pendant un jeu 1.x, deux JVM tournent, comme en v1 (≈ 950 Mo).
− **Expérience** : la boîte de variantes d'un jeu 1.x est celle de la v1, sélectionnable au clic seulement. Le tracker reste ouvert dans la v2 pendant le jeu 1.x, comme le processus parent de la v1 le gardait ouvert.
− **Tests** : l'écran d'attente et l'enchaînement complet ont été vérifiés à la main sous Linux (Xephyr). Les tests automatiques couvrent le catalogue, la commande et l'arborescence de processus. **Windows et macOS restent à vérifier sur une vraie installation.**
