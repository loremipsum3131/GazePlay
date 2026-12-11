# Synthèse de la refonte GazePlay — état au 11 décembre 2026

> Ce document résume, par rapport à la version d'origine (GazePlay 1.x), tout ce qui a été fait.
> Le détail se trouve dans [ROADMAP](ROADMAP.md), [AUDIT](AUDIT.md), [ARCHITECTURE](ARCHITECTURE.md), [GAME-SDK](GAME-SDK.md), [GAZE-COMPAT](GAZE-COMPAT.md) et les [ADR](adr/README.md).
>
> Tout se trouve sur des branches **locales** empilées (`refonte/fondations` → `refonte/phase0-securite` → `refonte/v2-socle`). Rien n'a été poussé.

## 1. En bref

| | Version d'origine (1.x) | Aujourd'hui |
|---|---|---|
| Démarrage jusqu'à la fenêtre | 4,5 s | **1,8 s** (v2) |
| Mémoire au menu | 472 Mo | **302 Mo** |
| Mémoire pendant une partie | ≈ 950 Mo (2 JVM) | **308 Mo** (1 JVM) pour un jeu porté |
| Archive Linux | ≈ 730 Mo | **562 Mo** pour la v1 assainie ; bibliothèques de la v2 : **16 Mo** |
| Ajouter un jeu | 4 classes, modifications dans le cœur (vignette, CSV, `if` dans la boîte de variantes) | **1 classe annotée + ses ressources**, rien à modifier ailleurs |
| Libération des ressources d'un jeu | `dispose()` manuel, souvent vide | automatique, avec détection des fuites dans les tests |
| Build | Gradle 7.3.3, Java 17, JavaFX 17, Spring Boot, **cassé** (dépendance disparue de JCenter) | v1 réparée ; v2 sur Gradle 9.9, Java 25, JavaFX 25, compilation stricte, dépendances verrouillées par SHA-256 |
| Sécurité | `chmod -R 777` au lancement, téléchargements non vérifiés, `Runtime.exec(String)` | supprimés ou corrigés ; audits de sécurité à chaque étape |
| Tests | les tests écrasaient le vrai `~/GazePlay` | jamais le vrai dossier utilisateur ; 110+ tests v2, dont des parties jouées au regard simulé |
| Choix du jeu | au clic seulement | **au regard** (jauge) ou au clic |

Ce qui n'a **pas** changé, et c'est voulu : la compatibilité avec les eye-trackers déjà pris en charge (Tobii sous Windows et Linux, mode souris). Chaque changement touchant au regard a été relu par l'agent `gaze-compat-guardian`.

### Poids (Linux x64, mesuré le 11 décembre 2026)

| Composant | Distribution 1.x | v2 (`:app:installDist`) |
|---|---|---|
| Moteur : menu, plateforme, regard, SDK | 54 Mo (cœur 41 + autres modules 13) | **1,5 Mo** |
| Bibliothèques tierces | 66 Mo (dont ffmpeg 28 Mo) | **2,6 Mo** (picocli, logback, slf4j) + Tobii JNI 3,6 Mo, également présente en v1 |
| JavaFX | 46 Mo (7 modules) | **9,9 Mo** (4 modules utiles) |
| Jeux | 280 Mo pour 76 jeux (≈ 3,7 Mo par jeu) | 1,5 Mo pour 3 jeux, qui pèsent 0,5 Mo en moyenne |
| Java (JRE) | 253 Mo (JRE 17 complet) | pas encore empaqueté : image jlink à venir (phase 1) |
| Pilotes Tobii Linux | 34 Mo | inchangé, à embarquer à l'identique |
| **Total** | **713 Mo** installés (archive 562 Mo) | **18 Mo** d'application, hors Java et hors pont 1.x |

Pendant la migration, une installation v2 comprendra aussi la distribution 1.x pour les jeux non portés (ADR-0010). Ce surcoût baisse à chaque vague de portage.

## 2. Analyse et organisation

- **Audit chiffré de la v1** ([AUDIT](AUDIT.md)) : poids, mémoire, dette, sécurité, tests, et 76 jeux inventoriés.
- **Architecture cible**, **contrat du SDK de jeu** et **contrat de compatibilité eye-tracker** (GAZE-COMPAT) : invariants, écarts v1/v2 et protocole de validation sur matériel.
- **10 décisions d'architecture (ADR)**, dont les trois que vous avez validées :
  - abandon de Windows 32 bits (ADR-0005) ;
  - nouveau dépôt pour la v2, avec un historique nettoyé (ADR-0008, option C) ;
  - choix du jeu au regard dans le menu.
- **Outillage Claude** : `CLAUDE.md` (règles du projet) et `.claude/` :
  - 6 agents : gardien du regard, relecteur Java, auditeur sécurité, build, portage, optimisation des ressources ;
  - 7 skills : `roadmap`, `build`, `revue`, `gaze-check`, `new-game`, `port-game`, `optimize-assets` ;
  - 2 workflows : revue multi-agents, portage en série.
- **Scripts** :
  - mesure du démarrage et de la mémoire ;
  - audit du poids des ressources ;
  - extraction des traductions du CSV v1 ;
  - extraction du catalogue des jeux v1 ;
  - sommes de contrôle multi-plateformes.

## 3. Phase 0 — la v1 assainie (sans changer son fonctionnement)

- **Build réparé** : le SDK EyeTribe, disparu avec JCenter, est intégré au dépôt. Sans cela, la v1 ne compilait plus.
- **`chmod -R 777` supprimé** des lanceurs, des archives et de la CI. Les installations laissées en 777 sont réparées au démarrage.
- **Tous les téléchargements du build vérifiés par SHA-256** (JRE, OpenJFX, pilotes Tobii), au téléchargement comme à l'extraction.
- **`Runtime.exec(String)` remplacé** par une ouverture de dossier sûre. Cela corrige au passage un chemin `C:\Users\…` codé en dur et une commande Linux invalide.
- **Dépendances** :
  - retirées : Kafka, JDBC, HSQLDB, Flyway, `jmf`, `servlet-api`, etc., embarqués sans raison ;
  - versions alignées, ce qui corrige un plantage latent de l'export vidéo ;
  - mises à jour de sécurité : logback, commons-io, org.json ;
  - JCenter et `mavenLocal` retirés.
- **Lanceurs Linux et macOS réécrits** depuis un modèle unique :
  - chemins résolus depuis le script ;
  - plus d'arrêt silencieux sans pilotes Tobii ;
  - les profils AFSR et BERA enfin transmis ;
  - l'archive ARM retrouve son lanceur.
- **Poids** :
  - `back.gif` (38 Mo, inutilisé depuis 2018) supprimé ;
  - ffmpeg des autres plateformes retiré de chaque archive : 730 → 562 Mo pour Linux.
- **Tests isolés** du dossier de l'utilisateur.
- **CI** : actions épinglées et permissions minimales. Rien n'a encore été exécuté, faute de push.

## 4. La v2 — un nouveau socle

### Build (`v2/`, build autonome)
- **Versions** : Gradle 9.9.4 (Kotlin DSL) et Java 25 LTS, installé automatiquement ; JavaFX 25.
- **Compilation stricte** : avertissements traités comme des erreurs, Error Prone, formatage Spotless, couverture JaCoCo.
- **Dépendances** : verrouillées par SHA-256 pour toutes les plateformes, dépôts centralisés, jitpack limité à la seule bibliothèque Tobii.
- **Ajout d'un jeu** : tout dossier `games/<jeu>/` est inclus automatiquement, et sa vignette et ses textes sont vérifiés au build.

### Chaîne du regard (`platform/gaze-*`)
- Échantillons, géométrie multi-écran, source abstraite, file d'échantillons, répartition entrée/déplacement/sortie, détection de fixation, détection d'un tracker figé.
- **Tobii** : même bibliothèque JNI et même fréquence que la v1. Un tracker absent ou en panne est signalé, l'application ne plante pas.
- **Souris** : même fonctionnement qu'en v1, avec deux canaux. La souris passe par les événements JavaFX, le tracker par la plateforme.
- **Écarts volontaires et documentés** (GAZE-COMPAT §2 bis) :
  - choix au regard dans le menu ;
  - garde « sortir puis revenir » : un écran qui apparaît sous un regard immobile ne s'active jamais tout seul ;
  - défilement du menu au regard.

### SDK de jeu (`platform/sdk`)
- **Un jeu = une classe** annotée `@GazePlayGame`. Le processeur d'annotations enregistre le jeu et vérifie sa déclaration à la compilation.
- **Services fournis** :
  - regard et souris unifiés (`onDwell`, `onGaze`) ;
  - images décodées à la taille d'affichage ;
  - sons ;
  - traductions par jeu ;
  - réglages v1 ;
  - statistiques ;
  - générateur aléatoire rejouable ;
  - **images de l'utilisateur**, décodées en arrière-plan, robustes aux fichiers corrompus ou géants.
- **`GameScope`** : animations, écouteurs et minuteries sont libérés automatiquement à la sortie du jeu.
- **`GameHarness`** pour les tests : il joue la partie au regard simulé et vérifie qu'aucune fuite mémoire ne reste.
- **Ressources partagées** entre les jeux d'un même module (`sharesResourcesWith`).

### Application (`app`)
- **Une seule JVM, sans Spring.**
- **Ligne de commande compatible v1** : les raccourcis `--game ColoredBubbles --variant EnumGameVariant:…` fonctionnent toujours.
- **Réglages lus dans le `GazePlay.properties` de la v1**, en lecture seule. Les anciennes clés et les 21 langues sont pris en charge.
- **Menu par catégories** :
  - sélection au regard (jauge) ou au clic ;
  - défilement au regard ;
  - bouton Accueil en jeu au clic seul.
- **Touche de sortie `QUIT_KEY`** ; avertissement unique, sans fenêtre bloquante, si le tracker n'est pas disponible.

## 5. Jeux portés (vague 0)

| Jeu v1 | v2 | Notes |
|---|---|---|
| ColoredBubbles | `bubbles` | 5 variantes ; gameplay et minutage identiques, y compris le piège v1 « fixation 0 = immédiat » |
| PortraitBubbles | `bubbles-portrait` | photos de l'utilisateur ou images par défaut ; les éclats montrent la photo éclatée |
| Creampie | `creampie` | zone de détection carrée comme en v1, cible désactivée pendant le lancer |

Les 3 jeux sont traduits en 21 langues. Leurs vignettes ont été recompressées (exemple : 267 Ko → 27 Ko).

## 6. Les 72 autres jeux : le pont legacy (ADR-0010, proposée)

- **Dans le menu** : les jeux v1 pas encore portés apparaissent mélangés aux jeux portés, avec leur vignette et leur nom traduit.
- **Au lancement** : la v2 utilise la **distribution 1.x installée**, dans son propre processus, comme la v1 lançait déjà chaque jeu. Le regard de ces jeux reste celui de la v1.
- **Pendant le jeu 1.x** : la v2 n'a aucune cible de regard et suspend sa lecture du tracker. Elle attend la fin de tous les processus lancés, y compris celui qu'ouvre la boîte de variantes 1.x.
- **Correctifs issus des relectures** :
  - sous Windows, le jeu 1.x a son propre dossier de DLL Tobii (sinon regard figé au centre) ;
  - `user.home` est transmis jusqu'au jeu, et le JRE 1.x est obligatoire ;
  - une installation modifiable par un autre compte est refusée ;
  - les arguments transmis à la v1 sont contrôlés.
- **Retrait** : un jeu disparaît du pont dès qu'il est porté. Le module sera supprimé avec le dernier portage.

## 7. Revues et vérifications

- **Relectures** : chaque étape a été relue par les agents dédiés (Java, regard, sécurité), et tous leurs constats bloquants et majeurs ont été corrigés. Exemples :
  - canal souris refait ;
  - test de fuite qui ne testait rien ;
  - écrans qui s'enchaînaient seuls ;
  - décodage des photos sur le thread graphique ;
  - DLL Tobii verrouillées sous Windows.
- **Tests** : `./gradlew check` est vert (compilation stricte, tests unitaires, tests JavaFX dans un écran virtuel, formatage, vérification des ressources).
- **Essais manuels sous Linux, en mode souris** : menu, jeux portés, jeux v1 via le pont, retour au menu, aucun lancement tout seul.

## 8. Ce qui reste à faire

**Décision attendue de votre part**
- Valider **ADR-0010** : le pont lance la distribution 1.x hors processus, au lieu de faire tourner les jeux v1 dans la JVM v2.
- Restent mis de côté, sans être tranchés : EyeTribe, melordi, picto-pick, side-projects, certificats de signature.

**À tester sur matériel** (impossible ici)
- Tobii sous Windows et sous Linux : jeux portés, jeux 1.x via le pont, retour au menu.
- Logiciels qui pilotent le curseur (Dynavox, Windows Eye Control).
- macOS.

**Travaux suivants**
- **Installeurs v2** (jlink/jpackage) embarquant la distribution 1.x, avec un manifeste SHA-256 vérifié avant chaque lancement.
- **Phase 3** : profils, écriture des réglages, statistiques, limiteur de partie v1 (score/temps), priorité d'affichage des jeux, réglages de jauge pour les malvoyants.
- **Phase 4** : portage des 72 jeux restants par vagues (skill `port-game`, workflow `port-games`).
- **Phase 0, points restants** : ffmpeg dans `/tmp` partagé, POI 4.0.0, JRE 17.0.2, séparation build/publication dans la CI.
- **Premier push**, puis CI sur les 3 OS.

## 9. Essayer

```bash
cd v2 && ./gradlew check                       # tout vérifier
cd v2 && ./gradlew :app:run -PgazeplayHome=/tmp/gp-home --args="--windowed"     # jeux portés seuls
cd v2 && ./gradlew :app:run -PgazeplayHome=/tmp/gp-home \
    -PlegacyHome=<distribution 1.x> --args="--windowed"                          # + les 72 jeux v1
```

`-PgazeplayHome` garantit que le vrai `~/GazePlay` n'est jamais touché pendant les essais.
