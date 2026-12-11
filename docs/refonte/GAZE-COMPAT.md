# Contrat de compatibilité eye-tracker

> **Règle d'or : aucune version ne sort si un dispositif fonctionnant en v1 ne fonctionne plus.**
> Toute modification de la chaîne du regard passe par l'agent `gaze-compat-guardian`.

## 1. Matrice de support à préserver

| Dispositif | Windows x64 | Linux x64 | macOS | Mécanisme v1 | v2 |
|---|---|---|---|---|---|
| Souris / curseur piloté (Tobii Dynavox Computer Control, Windows Eye Control, Smartbox, etc.) | ✅ | ✅ | ✅ | événements souris JavaFX | `gaze-mouse` — **identique** |
| Tobii Stream Engine (4C, Eye Tracker 5, EyeX, IS4/IS5…) | ✅ | ✅ (pilotes Tobii Linux) | ❌ | JNI `TobiiStreamEngineForJava:5.0`, polling 10 ms | `gaze-tobii` backend **JNI hérité par défaut**, backend FFM derrière option jusqu'à validation matérielle |
| Windows x86 (32 bits) + Tobii | ✅ | — | — | natifs x86 du jar | à décider (ADR-0005) |
| EyeTribe | ✅ | ✅ | ✅ | `eyetribe-java` (serveur local) | `gaze-eyetribe` optionnel, déprécié (ADR) |

## 2. Invariants (testés)

1. **Coordonnées** : ratio Tobii `(rx, ry)` → `x = rx × largeurÉcran + xÉcran`, `y = ry × hauteurÉcran + yÉcran`, avec l'écran **courant** de la fenêtre.
2. **Événements** : `GAZE_ENTERED` à l'entrée dans les bornes d'une cible, `GAZE_MOVED` tant qu'on y reste, `GAZE_EXITED` à la sortie, à la désactivation ou au retrait de la cible.
3. **Fixation** : une action « dwell » se déclenche après `FIXATION_LENGTH` ms continues sur la cible (valeur du profil) ; la jauge de progression suit la même durée.
4. **Cibles désactivées** (`isDisable()`) et invisibles : ne reçoivent rien.
5. **Absence de tracker** : l'application démarre, signale le problème, bascule proposée vers la souris ; jamais de blocage du thread JavaFX.
6. **Tracker figé** : séquence `0.5, 0.5` constante > 2 s ⇒ alerte (c'est le symptôme d'une erreur avalée par la lib JNI).
7. **Configuration** : `EYE_TRACKER=mouse_control|tobii|eyetribe` relu tel quel ; aucune perte de réglage à la mise à jour.
   - Constat v1 : depuis 2022 (commit `bddc3f1e8`) le code lit `EYE_TRACKER` / `FIXATION_LENGTH` (défauts `tobii` / 2000 ms) ; les fichiers plus anciens utilisent `EYETRACKER` / `FIXATIONLENGTH`, **ignorés silencieusement** aujourd'hui. La migration v2 lit les deux formes (la forme récente prime) et réécrit la forme récente.
   - Écriture v2 (`SettingsWriter`) : seules les clés modifiées à l'écran de réglages sont écrites (`EYE_TRACKER` en forme récente, l'ancienne clé reste dans le fichier et n'est plus lue) ; toutes les autres clés sont conservées ; format `Properties.store` ; copie `GazePlay.properties.bak` avant la première écriture.
8. **Replay** : les sessions enregistrées en v1 restent rejouables (import).

### 2 bis. Sémantique v1 précise et écarts assumés en v2 (revue du 2026-12-11)

| Point | v1 | v2 | Statut |
|---|---|---|---|
| Délai de déclenchement | `ProgressButton` / `ProgressPortrait` : 300 ms + `FIXATION_LENGTH` ; `GazeIndicator` : `FIXATION_LENGTH` | `DwellDetector(startDelay, fixation…)`, constante `V1_BUTTON_START_DELAY` | Parité (à appliquer au portage) |
| Après déclenchement | une fois par visite ; sortir puis revenir pour réarmer | `repeat = false` | Parité |
| Cible désactivée sous le regard puis réactivée | aucun événement, puis `MOVED` (pas de réarmement) | `EXITED`, puis rien tant que le regard n'est pas sorti puis revenu | Parité de comportement (pas de double validation) |
| Action d'un bouton désactivé en cours de jauge | peut se déclencher (timeline non arrêtée) | annulée | Écart assumé (correction) |
| Cible invisible | reçoit le regard (une dizaine de jeux s'en servent : ninja, whereisit, TowerDefense, bottle, pet, trainSwitches, rockPaperScissors, flowerOfNumbers, gazeplayEval) | idem : la visibilité n'entre **pas** dans `isActive()` | Parité |
| Ordre des événements A → B | arbitraire (HashMap) | toujours `EXITED(A)` puis `ENTERED(B)` | Écart assumé (déterminisme) |
| Échantillons entre deux frames | tous traités (un `runLater` par échantillon et par nœud) | tous traités en une passe par frame (`SampleQueue`) | Parité sans inondation du thread FX |
| Tracker absent (lib JNI) | centre de l'écran (0,5 ; 0,5) traité comme un regard | invalide immédiatement, statut `UNAVAILABLE` | Écart assumé (correction) |
| Position figée ailleurs ≥ 2 s (regard perdu) | un dwell en cours peut se terminer | échantillons invalides (statut inchangé) ⇒ `EXITED` après 300 ms de grâce | Écart assumé ; règle exacte à confirmer sur matériel (test §4.7) |
| Souris (canal) | événements natifs `MOUSE_ENTERED/MOVED/EXITED` du nœud : picking JavaFX (nœud du dessus seulement, invisibles et `mouseTransparent` exclus), **recalculé à chaque image** même curseur immobile | identique : `FxGazeService` écoute les mêmes événements natifs (pas de hit-test maison) ; vérifié par des tests à pointeur réel (`fxPointerTest`) | Parité |
| Souris en mode Tobii | les jeux réagissent aussi à la souris (aidant) ; même dwell pour les deux canaux : une entrée de l'un relance, une sortie de l'un annule | identique (deux canaux, un seul `DwellDetector`) | Parité |
| `ProgressButton`/`ProgressPortrait` avec fixation **0** (`assignIndicator(e, 0)`) | une timeline JavaFX de durée nulle **ignore son délai de 300 ms** : action **immédiate** à l'entrée (vérifié en JavaFX 25) | à porter avec `onGaze` + `ENTERED`, pas avec un `DwellSpec` | Parité — piège de portage |
| Bubbles `FIX` : grossissement | seulement au survol souris (filtres `MOUSE_*` sur le cercle) | au regard et à la souris, centré | Écart assumé (retour visuel ; éclatement au même instant) |
| Choix du jeu (menu, variantes) | clic seul ; flèches de défilement au survol | clic **ou fixation** (minutage bouton v1 : 300 ms + `FIXATION_LENGTH`, jauge), y compris au survol de la souris (conséquence assumée pour l'aidant) | Évolution validée par le porteur du projet le 2026-12-11 |
| Écran qui apparaît sous un regard ou un pointeur immobile | sans objet (clic seul) | une tuile n'est armée qu'après avoir constaté que ni le regard ni le pointeur ne sont dessus **pendant 250 ms d'affilée** (garde de position). La durée couvre la fenêtre qui apparaît sous un pointeur immobile : JavaFX ne connaît le survol qu'après quelques images, ce qui a lancé un jeu tout seul pendant un essai. Vignettes dans un cadre de taille fixe, pour qu'aucune tuile ne glisse sous le regard pendant leur chargement | Évolution |
| Pointeur piloté par le regard via un autre logiciel qui peut aussi cliquer (TD Control) | mode souris, menu et bouton Accueil au clic : un clic par fixation dans le coin quitte la partie | mode souris inchangé. Option `GAZE_DRIVEN_CURSOR` (`true`/`keyboard`) : les tuiles ignorent les clics (fixation GazePlay armée après sortie) ; bouton Accueil avec confirmation en bas de l'écran, à sa taille, valable 3 s, qui ne compte que si le pointeur est venu dessus ; ou bouton absent (touche Q). Jeux 1.x du pont non protégés. Guide `docs/guides/tobii-dynavox-td-control.md` | Évolution (à valider sur TD I-13) |
| colorblend : canal tracker | jamais inscrit auprès du gestionnaire de regard : le tracker n'y faisait rien, le jeu ne se jouait qu'à la souris | `DwellSpec.of` sur les deux canaux, comme tous les jeux | Évolution (correction) |
| colorblend : clic immédiat sur une couleur ou le verre | `setOnMouseClicked` / `setOnAction` | non porté : le SDK n'expose pas le clic ; la souris choisit par fixation (`FIXATION_LENGTH`) | Écart (canal clic absent du SDK, voir ROADMAP) |
| rockpaperscissors : signe choisi pendant le résultat | `setMouseTransparent(true)` : seule la souris était bloquée, le tracker pouvait le rechoisir et compter la manche deux fois | désactivé pour les deux canaux | Évolution (correction) |
| magicpotions : autres potions pendant un versement (4 s) | parent désactivé : souris bloquée, tracker actif | identique (même structure de nœuds) | Parité |
| Jeu v1 non porté lancé depuis le menu v2 | jeu lancé dans une nouvelle JVM, regard v1 ; le menu n'ouvrait pas le tracker | même commande, même code de regard v1 (ADR-0010). La v2 suspend sa lecture du tracker et n'a aucune cible de regard tant que l'arborescence 1.x tourne. Sous Windows, le jeu 1.x extrait les DLL Tobii dans son propre `LocalAppData`, car elles sont verrouillées par la v2. La connexion Stream Engine de la v2 reste ouverte : **à valider sur matériel** | Parité (à valider) |
| Défilement du menu | continu (0,002 `vvalue` par image) dès l'entrée sur les flèches | barres ▲/▼ : un demi-écran toutes les 400 ms après 300 ms, quelle que soit la longueur du menu | Écart assumé (toutes les rangées restent atteignables) |
| Bouton Accueil en jeu | clic seul | clic seul (un regard qui suit une cible dans le coin ne quitte jamais la partie) | Parité |
| Point masqué par un *clip* (ex. tuile sortie d'un `ScrollPane`) | clip du nœud lui-même respecté (`Node.contains`), clip des **ancêtres** ignoré par le canal regard ; tous respectés par la souris | clips du nœud et des ancêtres respectés par les deux canaux (aucun jeu v1 n'a de cible clippée ni dans un `ScrollPane`) | Écart assumé |
| Zone de détection de `ProgressPortrait` | bornes carrées du `StackPane` (`pickOnBounds`) : 2r × 2r | à reproduire au portage avec une zone carrée transparente (fait pour creampie) | Parité — piège de portage |
| Cible pendant son animation de sortie (`inuse = false`) | entrées ignorées, rien ne se cumule | cible désactivée pendant l'animation : réarmée seulement après sortie puis retour (règle §2) | Parité |
| `assignIndicator…` (minutage) | **dépend de l'appel** : `ProgressPortrait.assignIndicatorUpdatable` = `FIXATION_LENGTH` sans délai ; `ProgressButton.assignIndicatorUpdatable` et `ProgressPortrait.assignIndicator(e, n)` = 300 ms de délai puis la fixation (`n = 0` : immédiat, la timeline de durée nulle ignore son délai) ; relu à chaque entrée | sans délai → `DwellSpec.of(FIXATION_LENGTH)` ; avec délai → `DwellSpec.button(…)` ; lu au lancement du jeu | Parité (sauf changement du réglage en cours de partie) |
| Touche Échap | sortie du plein écran (JavaFX) | idem ; seule `QUIT_KEY` quitte un jeu | Parité |
| Choix du joueur au démarrage | écran au clic, toujours affiché sauf `--user`/`--default-user` ; le tracker du profil choisi est ouvert à chaque jeu | écran seulement s'il existe des profils nommés, tuiles au regard ou au clic (règles des tuiles du menu) ; l'écran utilise le tracker du profil par défaut, puis celui du profil choisi. Si les deux diffèrent, le service de l'écran est fermé et un nouveau créé : souris → Tobii ou Tobii → souris uniquement, **jamais** une connexion Tobii fermée puis rouverte | Évolution (à valider sur matériel : passage souris → Tobii) |
| Choix du tracker dans les réglages | `EYE_TRACKER` modifiable, pris en compte au jeu suivant (tracker recréé à chaque jeu) | `mouse_control` ou `tobii` (Tobii masqué sous macOS ; valeur `eyetribe` existante conservée tant qu'on ne la change pas) ; **pris en compte au redémarrage**, ce que l'écran et un avis indiquent ; le tracker en cours n'est jamais arrêté ni relancé | Écart assumé (redémarrage) |
| Réglage `FIXATION_LENGTH` modifié | relu à chaque entrée | appliqué aux écrans et jeux ouverts ensuite (les tuiles du menu sont recréées) | Parité au jeu suivant |

### 2 ter. Exigences pour l'adaptateur JavaFX (phase 3)

- Géométrie d'écran : `Screen.getBounds()` (pas `getVisualBounds()`), écran trouvé depuis le coin de la fenêtre + 1 px comme `CurrentScreenSupplier`, publiée dans un champ `volatile` par le thread FX (le poller la lit à 100 Hz).
- `isActive()` = `!node.isDisable()` (drapeau propre au nœud, comme v1) et nœud attaché à la scène ; jamais la visibilité.
- Coordonnées : les jeux v1 lisent les coordonnées **locales** du nœud (`GazeEvent.getX/getY`) : convertir avec `screenToLocal` ; `ENTERED`/`MOVED` portent l'heure d'entrée en ms, `EXITED` porte −1 (pont v1).
- Désinscription d'un `Pane` : désinscrire aussi ses enfants (comportement de `removeEventFilter` v1).
- `stop()` d'une source peut bloquer jusqu'à 1 s : jamais sur le thread FX.
- Replay : horodatages dans la base `System.nanoTime()`.

## 3. Tests

| Niveau | Contenu | Quand |
|---|---|---|
| Unitaires `gaze-api` | conversions, multi-écran, dwell, entrées/sorties, cible désactivée/retirée | chaque build |
| Contrat `GazeSourceContractTest` | suite abstraite que **chaque** source doit passer (start/stop idempotents, pas d'exception à l'absence de matériel, échantillons horodatés monotones) | chaque build |
| `GazeSimulator` | rejoue des trajectoires (dont des enregistrements réels v1) dans le pipeline | chaque build |
| Natifs | chargement des `.dll`/`.so` sur runner Windows et Linux (sans matériel : init doit échouer proprement) | CI matrice |
| Canal souris réel | `fxPointerTest` (tag `pointer`, `java.awt`/JavaFX `Robot`) : pointeur sur la cible, cible qui glisse sous un pointeur immobile, occlusion — **hors `check`** (dépend du serveur d'affichage) ; à lancer dans un écran imbriqué (`Xephyr`), jamais sur le bureau d'un développeur | avant chaque release et à chaque modification de `FxGazeService` |
| Matériel réel | protocole §4 | avant chaque release |

## 4. Protocole de validation matérielle (avant release)

Pour chaque couple (OS, tracker) disponible :
1. Installer depuis l'installeur de la release candidate sur une machine propre.
2. Calibrer avec l'outil Tobii, lancer GazePlay, sélectionner le tracker.
3. Vérifier : le pointeur de regard suit l'œil sur les 4 coins et le centre ; en multi-écran, déplacer la fenêtre sur l'écran secondaire et revérifier.
4. Jouer 2 minutes à : un jeu de visée (bubbles), un jeu de sélection (whereisit), un jeu à fixation longue (memory).
5. Débrancher le tracker en cours de partie : alerte affichée, pas de plantage ; rebrancher : reprise.
6. Regard détourné / yeux fermés > 2 s avec un tracker branché : journaliser les ratios bruts de `Tobii.gazePosition()` (dernière position figée au bit près, ou valeurs invalides transmises telles quelles ?) — fixe la règle « regard perdu ».
7. Fixation volontaire de 5 s sur une cible : aucune égalité au bit près sur 2 s, aucun faux « regard perdu ».
8. Balayages rapides sur petites cibles (bubbles, ninja) et bouton désactivé puis réactivé sous le regard.
9. Consigner le résultat dans `docs/refonte/validation/<version>.md` (OS, modèle, firmware, pilote, résultat, captures).

## 4 bis. Comportement observé de la bibliothèque JNI héritée (2026-12-11, Linux x64, sans tracker)

- Au premier appel, elle copie ses natifs dans `user.home/.tobiiStreamEngineForJava` puis les charge.
- Sans tracker, l'initialisation échoue (code `-2`, visible seulement dans sa sortie console) **sans exception ni indicateur** ; chaque appel renvoie ensuite `{0.5, 0.5}`. Le champ interne `errorReported` reste `false` : seule la détection de position figée permet de savoir que le tracker est absent.
- `libtobii_stream_engine.so` est livrée avec une **pile exécutable** (la JVM affiche « might have disabled stack guard ») : point à traiter dans le backend FFM (bibliothèque officielle Tobii à jour).
- Code natif (désassemblage de `libtobii_jni_stream_engine.so`) : la position est un statique initialisé à `{0.5f, 0.5f}`, mis à jour par un callback Tobii **sans tester la validité**, et relu par `gazePosition()`.
- v2 (`TobiiJniGazeSource`) : la valeur initiale exacte `(0.5, 0.5)` est invalide **immédiatement** (statut `UNAVAILABLE`) ; une autre position figée au bit près pendant 2 s devient invalide (regard perdu, statut inchangé). Vérifié par des tests unitaires, un test de bout en bout source → répartiteur → fixation, et un test d'intégration qui exécute la vraie bibliothèque.
- **Correctif** : une première version de ce document affirmait qu'aucune fixation ne pouvait aboutir au centre sans tracker ; c'était faux pendant les 2 premières secondes (le gel n'était détecté qu'au bout de 2 s). Corrigé le jour même suite à la revue du gardien.

## 5. Natifs et licences

- Les binaires `tobii_stream_engine` sont distribués par Tobii sous licence propre : vérifier les conditions de redistribution avant de changer de mode de distribution (ADR-0003).
- Emplacement : `app/lib/native/<os>-<arch>/`, chargés par chemin absolu depuis le dossier d'installation, jamais depuis le répertoire courant ni un dossier inscriptible par tous.
- Linux : installation des pilotes/règles udev par le paquet `.deb`/`.rpm` (post-install) ou documentée ; plus de script interactif au lancement, plus de `chmod 777`.
