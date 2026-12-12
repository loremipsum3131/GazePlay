# Contrat de compatibilité eye-tracker

> **Règle d'or : aucune version ne sort si un dispositif fonctionnant en v1 ne fonctionne plus.**
> Toute modification de la chaîne du regard passe par l'agent `gaze-compat-guardian`.

## 1. Matrice de support à préserver

| Dispositif | Windows x64 | Linux x64 | macOS | Mécanisme v1 | v2 |
|---|---|---|---|---|---|
| Souris / curseur piloté (Tobii Dynavox Computer Control, Windows Eye Control, Smartbox, etc.) | ✅ | ✅ | ✅ | événements souris JavaFX | `gaze-mouse` — **identique** |
| Tobii Stream Engine (4C, Eye Tracker 5, EyeX, IS4/IS5…) | ✅ | ✅ (pilotes Tobii Linux) | ❌ | JNI `TobiiStreamEngineForJava:5.0`, polling 10 ms | `gaze-tobii` backend **JNI hérité par défaut** ; backend FFM derrière `--tobii-backend ffm` jusqu'à validation matérielle (§4 ter) |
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
   - Profils en lien symbolique (décision utilisateur du 2026-12-12) : `~/GazePlay/profiles` ou `~/GazePlay/profiles/<nom>` en lien (autre disque, jonction Windows) sont **suivis comme en v1** : listés, `GazePlay.properties` (donc `EYE_TRACKER`) lu et écrit, statistiques lues et écrites dans la cible. Le lien suivi est journalisé en INFO (profil, cible réelle). Réglages et statistiques sont confinés au dossier réel du profil ; un lien *sous* `statistics/` (ou `statistics` lui-même en lien) n'est jamais suivi : la suppression efface le lien, pas sa cible, et l'export refuse d'écrire dans le dossier exporté, par le lien comme par sa cible. Seul le nom reste contrôlé (`..`, séparateurs, noms de périphériques Windows, chiffres non décimaux) : un `--user` refusé affiche un avis qui nomme le profil et la raison exacte. Auparavant, un profil en lien était ignoré et l'application retombait sur le profil par défaut (souvent la souris au lieu de Tobii).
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
| Écran qui apparaît sous un regard ou un pointeur immobile | sans objet (clic seul) | une tuile n'est armée que canal par canal : le tracker une fois ses échantillons hors de la tuile pendant 250 ms d'affilée ; le pointeur une fois un **vrai mouvement** du pointeur constaté hors de la tuile (ou une vraie sortie) après l'apparition de l'écran. Le survol JavaFX ne suffit plus : il est connu tard (plus de 250 ms) pour une fenêtre ou un écran qui apparaît sous un pointeur immobile, et une tuile se lançait seule (constaté deux fois). Vignettes dans un cadre de taille fixe | Évolution |
| Pointeur piloté par le regard via un autre logiciel qui peut aussi cliquer (TD Control) | mode souris, menu et bouton Accueil au clic : un clic par fixation dans le coin quitte la partie | mode souris inchangé. Option `GAZE_DRIVEN_CURSOR` (`true`/`keyboard`) : les tuiles ignorent les clics (fixation GazePlay armée après sortie) ; bouton Accueil avec confirmation en bas de l'écran, à sa taille, valable 3 s, qui ne compte que si le pointeur est venu dessus ; ou bouton absent (touche Q). Tuiles Statistiques et Réglages du menu : même confirmation ; suppression des statistiques confirmée seulement après 3 s, par un pointeur venu sur « Oui » une fois activé. Jeux 1.x du pont non protégés. Guide `docs/guides/tobii-dynavox-td-control.md` | Évolution (à valider sur TD I-13) |
| colorblend : canal tracker | jamais inscrit auprès du gestionnaire de regard : le tracker n'y faisait rien, le jeu ne se jouait qu'à la souris | `DwellSpec.of` sur les deux canaux, comme tous les jeux | Évolution (correction) |
| colorblend : clic immédiat sur une couleur ou le verre | `setOnMouseClicked` / `setOnAction` | non porté : le SDK n'expose pas le clic ; la souris choisit par fixation (`FIXATION_LENGTH`) | Écart (canal clic absent du SDK, voir ROADMAP) |
| rockpaperscissors : signe choisi pendant le résultat | `setMouseTransparent(true)` : seule la souris était bloquée, le tracker pouvait le rechoisir et compter la manche deux fois | désactivé pour les deux canaux | Évolution (correction) |
| magicpotions : autres potions pendant un versement (4 s) | parent désactivé : souris bloquée, tracker actif | identique (même structure de nœuds) | Parité |
| Jeu v1 non porté lancé depuis le menu v2 | jeu lancé dans une nouvelle JVM, regard v1 ; le menu n'ouvrait pas le tracker | même commande, même code de regard v1 (ADR-0010). La v2 suspend sa lecture du tracker et n'a aucune cible de regard tant que l'arborescence 1.x tourne. Sous Windows, le jeu 1.x extrait les DLL Tobii dans son propre `LocalAppData`, car elles sont verrouillées par la v2. La connexion Stream Engine de la v2 reste ouverte : **à valider sur matériel**. La touche Quitter annule un lancement en cours (un processus 1.x qui démarre quand même est arrêté aussitôt, il ne recouvre jamais un jeu v2 choisi entre-temps) et arrête un jeu 1.x en cours comme le bouton Arrêter | Parité (à valider) |
| Groupes de variantes (onglets v1 de `GameVariantDialog`) | boutons radio au clic | tuiles de groupe : fixation au minutage bouton armée après sortie (`registerDwellArmedAfterLeave`), clic sauf `GAZE_DRIVEN_CURSOR`, comme les tuiles de variantes ; le groupe affiché n'est pas sélectionnable | Évolution (mêmes règles que les tuiles) |
| « Chantons » (vidéos YouTube, ADR-0017) | sans objet | vignette d'accueil et tuiles de vidéos : mêmes règles que les tuiles de jeu (minutage bouton, armement après sortie, clic sauf `GAZE_DRIVEN_CURSOR`, garde 400 ms) ; une seule ouverture par décision (3 s) **et aucune ouverture tant que la fenêtre de GazePlay n'a pas le focus** (le canal tracker ne voit pas le navigateur posé devant GazePlay) ; pendant la vidéo, écran **sans cible de regard**, bouton « Retour aux chansons » au clic seul (avec confirmation en `GAZE_DRIVEN_CURSOR`), retour automatique à la liste quand GazePlay reprend le focus (nouvelles cibles armées après sortie), touche Quitter vers l'accueil. La vidéo s'ouvre en onglet du navigateur, dans une page locale (`127.0.0.1`) qui intègre le lecteur `youtube-nocookie`. Le joueur ne peut pas quitter la vidéo au regard (navigateur) ; si le navigateur ne prend pas le focus, l'aidant revient par clic ou touche Quitter. Section Réglages désactivée avec `GAZE_DRIVEN_CURSOR` | Évolution (désactivée par défaut ; à valider sur matériel : Tobii en plein écran avec navigateur devant, TD Control) |
| `ProgressButton` v1 (bouton à jauge) | 300 ms + `FIXATION_LENGTH`, jauge à 0,5 dès l'entrée, cachée à la sortie et à la fin | composant SDK `ProgressButton` (`DwellSpec.button`, même jauge), remplace 5 copies dans les jeux ; aucun changement de `FxGazeService` | Parité |
| Défilement du menu | continu (0,002 `vvalue` par image) dès l'entrée sur les flèches | barres ▲/▼ : un demi-écran toutes les 400 ms après 300 ms, quelle que soit la longueur du menu | Écart assumé (toutes les rangées restent atteignables) |
| Bouton Accueil en jeu | clic seul | clic seul (un regard qui suit une cible dans le coin ne quitte jamais la partie) | Parité |
| Point masqué par un *clip* (ex. tuile sortie d'un `ScrollPane`) | clip du nœud lui-même respecté (`Node.contains`), clip des **ancêtres** ignoré par le canal regard ; tous respectés par la souris | clips du nœud et des ancêtres respectés par les deux canaux (aucun jeu v1 n'a de cible clippée ni dans un `ScrollPane`) | Écart assumé |
| Zone de détection de `ProgressPortrait` | bornes carrées du `StackPane` (`pickOnBounds`) : 2r × 2r | à reproduire au portage avec une zone carrée transparente (fait pour creampie) | Parité — piège de portage |
| Cible pendant son animation de sortie (`inuse = false`) | entrées ignorées, rien ne se cumule | cible désactivée pendant l'animation : réarmée seulement après sortie puis retour (règle §2) | Parité |
| `assignIndicator…` (minutage) | **dépend de l'appel** : `ProgressPortrait.assignIndicatorUpdatable` = `FIXATION_LENGTH` sans délai ; `ProgressButton.assignIndicatorUpdatable` et `ProgressPortrait.assignIndicator(e, n)` = 300 ms de délai puis la fixation (`n = 0` : immédiat, la timeline de durée nulle ignore son délai) ; relu à chaque entrée | sans délai → `DwellSpec.of(FIXATION_LENGTH)` ; avec délai → `DwellSpec.button(…)` ; lu au lancement du jeu | Parité (sauf changement du réglage en cours de partie) |
| Touche Échap | sortie du plein écran (JavaFX) | idem ; seule `QUIT_KEY` quitte un jeu | Parité |
| Choix du joueur au démarrage | écran au clic, toujours affiché sauf `--user`/`--default-user` ; le tracker du profil choisi est ouvert à chaque jeu | écran seulement s'il existe des profils nommés, tuiles au regard ou au clic (règles des tuiles du menu) ; l'écran utilise le tracker du profil par défaut, puis celui du profil choisi. Si les deux diffèrent, le service de l'écran est fermé et un nouveau créé : souris → Tobii ou Tobii → souris uniquement, **jamais** une connexion Tobii fermée puis rouverte. Tracker indisponible (ou non pris en charge) : avertissement non bloquant dès cet écran (invariant 5) | Évolution (à valider sur matériel : passage souris → Tobii) |
| Choix du tracker dans les réglages | `EYE_TRACKER` modifiable, pris en compte au jeu suivant (tracker recréé à chaque jeu) | `mouse_control` ou `tobii` (Tobii masqué sous macOS ; valeur `eyetribe` existante conservée tant qu'on ne la change pas) ; **pris en compte au redémarrage**, ce que l'écran et un avis indiquent ; le tracker en cours n'est jamais arrêté ni relancé | Écart assumé (redémarrage) |
| Profil (ou `profiles/`) en lien symbolique | suivi : listé, réglages et statistiques lus et écrits dans la cible | suivi de même, journalisé en INFO ; confinement au dossier réel du profil ; liens sous `statistics/` jamais suivis (invariant 7) | Parité |
| Réglage `FIXATION_LENGTH` modifié | relu à chaque entrée | appliqué aux écrans et jeux ouverts ensuite (les tuiles du menu sont recréées) | Parité au jeu suivant |
| Test de jouabilité fait à l'entrée du regard (v1 : connect4 `currentPlayer`/colonne pleine, slidingpuzzle `checkIfNeighbor`/pièce en mouvement) | entrée refusée ignorée ; la cible reste « regardée » : rien tant que le regard n'est pas sorti puis revenu, même si elle devient jouable sous un regard immobile | connect4 : cible jamais désactivée, autorisation décidée à `ENTERED` (`onGaze`), action et jauge ignorées sinon (`repeat = false`) — parité. **Ne pas remplacer ce test par `setDisable`** : une cible désactivée avant l'arrivée du regard reçoit `ENTERED` à sa réactivation et se déclenche seule | Parité — piège de portage |
| slidingpuzzle : pièces non voisines ou en mouvement | test à l'entrée (voir ligne précédente) | pièces désactivées (`setDisable`). Écart résiduel : une pièce devenue jouable sous un regard ou un pointeur immobile démarre sa jauge, ce qu'elle ne faisait pas en v1. Deux cas seulement : regard arrivé sur la pièce pendant son glissement de 100 ms ; aidant qui déplace des pièces à la souris pendant que le regard du joueur reste sur une pièce non voisine. Un joueur seul ne peut pas rendre jouable la pièce qu'il regarde | Écart assumé (négligeable) |
| cakes : zone de regard des boutons | canal tracker inscrit sur le disque du `ProgressButton` (`bt.getButton()`) ; souris sur le bouton entier (carré) | les deux canaux sur le bouton entier (carré de côté `buttonSize`) : zone tracker environ 27 % plus grande, aux coins ; aucun chevauchement entre boutons | Écart assumé (bénin) |
| cakes : variante « Hard » (modèle caché) | le modèle ne se révélait qu'au survol de la souris : injouable au tracker | variante non reprise (décision de l'utilisateur du 2026-12-12) | Retrait |
| math101 : 2 s d'attente par question (`onGameStarted(2000)`) | racine désactivée : souris bloquée, tracker actif ; une carte apparue sous un regard immobile démarre sa jauge (`FIXATION_LENGTH`), sous un pointeur immobile au bout des 2 s | identique (`root().setDisable`, `DwellSpec.of`) | Parité |
| horses : sélecteur de pion | `ProgressButton.disable()` jusqu'à sa 1ʳᵉ activation, puis écarté hors écran ; un regard déjà sur le pion à la maison reçoit `GAZE_ENTERED` à l'activation et le choisit après 300 ms + `FIXATION_LENGTH` | identique (`setDisable` + `DwellSpec.button`) | Parité (setDisable déjà en v1 : pas le piège connect4) |
| race / shooter : cible recyclée sous un pointeur immobile | nouveau nœud à chaque cible : un pointeur posé sur une cible touchée ne touche pas la suivante | emplacements réutilisés, inscription renouvelée à chaque vol ; le test « pointeur déjà dessus » (`isHover`) est fait une image après le déplacement (JavaFX ne met `hover` à jour qu'à l'impulsion suivante : testé immédiatement, il attrape la cible réapparue ailleurs) | Parité — piège de portage |
| race : main (`hand`) | non transparente à la souris : ses pixels opaques cachaient au pointeur les mouches passées derrière | `mouseTransparent` : la souris attrape aussi ces mouches ; tracker inchangé | Écart assumé (correction) |
| Vérification du calibrage (réglages, « Vérifier le calibrage ») | absente (seul l'outil Tobii) | écran de l'aidant ouvert au clic (avec `GAZE_DRIVEN_CURSOR` : même confirmation que les tuiles Statistiques/Réglages), par-dessus les réglages non enregistrés ; 9 cibles mesurées l'une après l'autre (centre, puis sens horaire), point de regard en direct. Une cible est mesurée quand une fixation reste dans 4 % de la diagonale (40 px au moins) : 300 ms ignorées puis moyenne sur 1 s ; une position plus proche d'une autre cible, un échantillon invalide ou un mouvement recommencent la fixation. Seuils (% de la diagonale de l'écran) : bon ≤ 3 %, moyen ≤ 6 %, au-delà « à recalibrer » (symbole + mot, jamais la couleur seule). Avec un tracker, seuls ses échantillons sont mesurés ; en mode souris, le pointeur. **Lecture seule** : `FxGazeService.record()` (aucun changement de `FxGazeService`, des coordonnées ni du dispatch). Tracker muet : message. Aucun outil Tobii lancé (aucune méthode documentée : Tobii Experience, TD Control / Eye Tracking Settings), seulement des instructions ; rien sous macOS | Évolution (à valider sur TD I-13 et Eye Tracker 5) |
| Vérification du calibrage : boutons (GAZE_DRIVEN_CURSOR) | sans objet | boutons au clic seul, garde de 400 ms après ouverture et fermeture de l'écran ; rangée de boutons éloignée des cibles du bas | Évolution (à valider sur TD I-13) |
| simon : touches pendant le tour de l'ordinateur | `setDisable` sur les 4 touches ; un regard arrivé pendant ce tour reçoit `GAZE_ENTERED` à la réactivation et lance la jauge (`FIXATION_LENGTH`) ; un regard resté sur la touche de la dernière note ne relance rien | identique (`setDisable`, `DwellSpec.of`) ; boucle de 16 ms remplacée par son effet perçu (`ComputerTurn` : 3 s, note 2 s, pause 1 s, main rendue 3 s après le début de la dernière note) | Parité (setDisable déjà en v1 : pas le piège connect4) |
| labyrinth : flèches et souris sélectionnée | flèches : possibilité testée à l'entrée ; une flèche devenue jouable sous un regard immobile reste inerte. Souris sélectionnée : case voisine libre = déplacement immédiat à l'entrée, case éloignée = désélection ; la sortie de n'importe quelle autre case interrompt la fixation sur la souris (jauge figée) ; jauges invisibles des cases (opacité 0) qui élargissent leur zone vers le bas | flèches : test à `ENTERED` (`onGaze`), sans `setDisable`, possibilité revérifiée à la fin de la fixation ; le reste identique, quirk compris ; une jauge par flèche (v1 : une seule timeline partagée entre les 4 flèches) | Parité (correction mineure à deux canaux) |
| towerdefense : bouton « vague suivante », blizzard, emplacements | bouton masqué (`setVisible`) mais sensible au tracker ; GIF du blizzard et disque de recharge : souris bloquée, tracker actif ; emplacements sensibles au tracker sous le disque de sélection (second disque possible) ; pièces qui tombent laissées dans la scène à opacité 0 : elles interceptaient la souris | identique, sauf les pièces : `mouseTransparent` puis retirées ; jauge d'une icône annulée à la fermeture du disque | Parité ; écart assumé (correction, souris) pour les pièces |
| Jeux qui suivent le point regardé (follow, cassebrique, gazeRace, surviveAgainstRobotsMouse, sprintFinish) | filtres `GAZE_MOVED`/`MOUSE_MOVED` sur la racine ou la scène, sans cible inscrite ; le tracker y arrivait pourtant : `addStats` inscrit la racine de la scène (commit `67bb9afdf`, 2020), dont le fond modena `.root` couvre tout l'écran ; souris : `MOUSE_MOVED` partout dans la fenêtre | `onGaze(root(), MOVED)` sur les deux canaux, coordonnées de la zone de jeu ; souris : `MOUSE_MOVED`/`MOUSE_DRAGGED` de la zone (pas au-dessus du bouton Accueil) | Parité |
| follow / cassebrique : centre exact de l'écran ignoré | follow : tracker seulement ; cassebrique : souris seulement (inversion v1) | (0,5 ; 0,5) invalidé en amont pour le tracker ; cassebrique garde le filtre (< 0,39 px du centre) sur les deux canaux, follow ne le reprend pas | Parité (écart négligeable) |
| pet : main sur le Biboule | souris seulement (filtre sur le Biboule non inscrit ; sa lecture directe de `Tobii.gazePosition()` ne s'exécutait jamais) ; tracker par la zone | Biboule inscrit (`onGaze`) : le tracker y place aussi la main, y compris hors de la zone, comme la souris en v1 ; boutons au minutage `ProgressButton`, zone = bouton entier (comme cakes) | Parité ; écart bénin |
| Canal d'un événement (room : 0,25° par `MOUSE_MOVED`, 0,1° par `GAZE_MOVED` ; draw : chaque point souris, un échantillon tracker sur 5) | deux gestionnaires distincts sur le nœud | `onGaze(node, ChannelGazeHandler)` (SDK) : mêmes inscriptions que `onGaze(node, NodeGazeHandler)` (gestionnaires `MOUSE_*` du nœud et cible du répartiteur), le canal est celui de l'inscription qui reçoit l'événement ; aucun changement des coordonnées, de la répartition ni des appels existants ; `FxGazeServiceTest` (dont `fxPointerTest`) | Parité — validée par le gardien (FxGazeService.registerBoth : mêmes inscriptions, même instance par canal ; FxGazeServiceTest dont fxPointerTest, SdkExtensionsTest) |
| Clic de l'aidant (colors, pianosight, colorblend) | `setOnMouseClicked` / `setOnAction` / `setOnMousePressed` | `caregiver().onClick` : `MOUSE_CLICKED` principal sans déplacement, ignoré 400 ms après le lancement et toujours avec `GAZE_DRIVEN_CURSOR` (ses clics sont les fixations du joueur) ; sélecteurs de fichiers seulement depuis un clic | Évolution — validée par le gardien : en GAZE_DRIVEN_CURSOR (TD Control, Eye Control) les actions de l'aidant au clic sont indisponibles, car ses clics ne se distinguent pas des fixations du joueur ; contournement documenté : désactiver GAZE_DRIVEN_CURSOR le temps du chargement. Le mode souris simple est inchangé. |
| room / draw : cadence du canal tracker | un `GAZE_MOVED` par lecture du tracker (lecture puis `sleep(10)` : ~98 Hz sous Linux, 64 à 100 Hz sous Windows selon la résolution du minuteur), même regard immobile ; souris : un `MOUSE_MOVED` par événement natif | un `MOVED` par échantillon valide (JNI à cadence fixe 10 ms : 100 Hz en moyenne ; FFM : 33 à 90 Hz selon le tracker), tous traités à l'image ; souris inchangée. room : ~10°/s au tracker (JNI), draw : 20 points/s ; regard figé > 2 s : arrêt (v1 : continuait) | Parité sous Linux ; écart possible sous Windows (jusqu'à ~1,5 fois plus rapide) et en FFM (plus lent) — à mesurer sur matériel |
| room / draw : glisser bouton enfoncé | `MOUSE_MOVED` seul : rien pendant un glisser ni au toucher | le canal pointeur inclut `MOUSE_DRAGGED` : un glisser commencé sur une flèche tourne la vue, y compris quand le pointeur sort de la flèche (JavaFX envoie le glisser au nœud enfoncé) ; draw trace pendant un glisser, coupé au bord de la zone ; écran tactile : le doigt tourne la vue ou dessine | Écart assumé (aidant, tactile ; joueur au regard non concerné) |
| draw : taille de la zone | scène ÷ 1,5 | zone de jeu ÷ 1,5, coordonnées locales des deux canaux | Écart assumé (négligeable) |
| pianosight : fixation des touches et du cercle | Timeline `FIXATION_LENGTH` sans délai créée à chaque `MOUSE_ENTERED`/`GAZE_ENTERED` de la touche attendue ; la sortie de n'importe quelle touche arrête la dernière ; cercle sans sortie ; tracker sans occlusion (touche noire + blanche dessous = deux notes) ; souris et tracker sur la même touche = deux Timelines (la seconde consommait la note suivante) | `onGaze`, décision à `ENTERED` (une touche allumée sous un regard immobile ne démarre rien, comme en v1), même Timeline sans délai, bizarreries conservées ; une jauge par touche : une seconde entrée (autre canal) la redémarre, une seule note | Parité ; correction pour deux canaux sur la même touche |
| trainSwitches : bouton « Reprendre » (variante Pause) | `setVisible(false)` hors pause : souris bloquée, tracker actif (exception ou train relancé en double) ; une Timeline `FIXATION_LENGTH` sans délai à chaque entrée | `setDisable` hors pause et reprise ignorée hors pause, `DwellSpec.of` ; un regard arrivé sur l'emplacement pendant la marche reprend la partie `FIXATION_LENGTH` après la pause, comme le pointeur en v1 ; un regard resté dessus depuis la reprise précédente ne relance rien avant d'être sorti puis revenu ; clic de l'aidant (`caregiver().onClick`) seulement pendant la pause | Écart assumé (correction tracker) ; parité souris |
| trainSwitches : aiguillages | Timeline `FIXATION_LENGTH` sans délai à chaque entrée sur le `Group` (cercle + courbe), une seule Timeline partagée : la sortie d'un aiguillage par un canal arrêtait la jauge d'un autre | `DwellSpec.of` par aiguillage sur le même `Group`, jauge commune à la couleur et à la taille de l'utilisateur | Parité ; correction mineure à deux canaux |
| Zone de suivi désactivée pendant un menu de fin puis réactivée (biboulejump, space : rectangle transparent couvrant la zone, `GAZE_MOVED`) | biboulejump : overlay recréé et réinscrit à chaque partie ; space : même overlay réactivé, `MOVED` reçu dès la réactivation (pas de réarmement) ; le jeu suit à nouveau le regard aussitôt | inscription `onGaze` fermée puis refaite à chaque nouvelle partie (`setDisable(false)` seul ne suffit pas : le regard ne sort jamais d'une zone plein écran, le répartiteur attend une sortie et n'envoie plus rien) ; souris : événements natifs inchangés | Parité — piège de portage |
| Couche modale dans la zone de jeu (colors : couleurs personnalisées) | 2ᵉ fenêtre modale (`Stage` `WINDOW_MODAL`) ouverte au regard, avec ses propres cibles | `gaze().modal(couche)` met `setDisable(true)` sur chaque cible du jeu hors de la couche et qui n'en est pas un ancêtre, inscrite avant ou pendant, puis la réactive à la fermeture si elle est encore désactivée. Si une autre couche ouverte la couvre encore, c'est la fermeture de cette dernière qui la réactive. Une cible déjà désactivée à l'ouverture le reste. Une désactivation par le jeu pendant la couche n'est pas conservée. Une couche imbriquée doit descendre de la précédente, et les cibles de la couche y sont placées avant `modal()`. Une cible désactivée sous le regard attend la sortie du regard (`waitingForExit`). Une cible réactivée qui se retrouve sous un regard immobile démarre une fixation complète (règle §2). | Évolution — validée par le gardien (garde anti-ancêtre testée) |
| Enregistrer / imprimer (colors) | boutons au clic ; `showSaveDialog` / `showPrintDialog` + `showPageSetupDialog` sur le thread FX, `printPage` sur le thread FX | `caregiver().saveImage` / `print` depuis `onClick` seulement (donc indisponibles avec `GAZE_DRIVEN_CURSOR`) ; dialogues natifs modaux sur le thread FX (boucle imbriquée : le jeu et ses cibles restent actifs derrière, comme en v1) ; recherche d'imprimante, encodage PNG et impression en arrière-plan ; plus de `showPageSetupDialog` (le dialogue d'impression suffit) ; image ajustée à la page avec ses proportions (v1 : étirée) | Parité au regard ; écart assumé (mise en page) |
| Variantes des dossiers de l'utilisateur (gazeplayEval) | `GameVariantDialog` : un bouton radio par dossier de `evals/`, au clic | une tuile par dossier (`UserFolderVariant`), mêmes règles que les tuiles de variantes (fixation au minutage bouton armée après sortie, clic sauf `GAZE_DRIVEN_CURSOR`), ajoutées quand la liste est lue en arrière-plan | Évolution (mêmes règles que les tuiles) — validée par le gardien |
| gazeplayEval / gazeplayEvalTest : fixation des images | cible tracker = l'image (`addEventFilter(imageRectangle)`), filtres souris et regard sur le `Group` (image + jauge + marque) ; 500 ms pour « voir » puis 2000 ms pour choisir, sans `FIXATION_LENGTH` ; visite démarrée à `GAZE_ENTERED` ou au premier `MOVED` si le regard est déjà là (`onEnteredOnceWhileMoved`, réarmé à la fin de `DELAY_BEFORE_SELECTION_TIME`) ; phases inactives : événements ignorés (`ignoreAnyInput`), sans `setDisable` | `onGaze(image)` sur les deux canaux, jauge et marque `mouseTransparent` ; mêmes durées fixes ; même règle ENTERED / premier MOVED (`CardState`) ; phases inactives ignorées sans `setDisable` (pas le piège connect4) | Parité ; écart bénin (souris : une marque qui dépasse de l'image n'est plus sensible) |
| gazeplayEval : 2 s d'attente par item (`onGameStarted(2000)`) et image masquée pendant la question | racine désactivée : souris bloquée, tracker actif ; image invisible encore atteignable par le tracker (ignorée dans cette phase) | identique (`root().setDisable`, visibilité hors de `isActive()`) | Parité |
| gazeplayEval : après une réponse | la jauge de l'autre image, les délais et les touches X/C (pendant l'attente de l'item suivant) pouvaient répondre une 2ᵉ fois ; `goNext` resté vrai : une flèche hors question ramenait les images | jauges et délais arrêtés, touches ignorées jusqu'à l'item suivant, flèche active seulement pendant la question | Écart assumé (correction) |
| colors : fixation sur le dessin | `CustomEventHandler` : `GazeIndicator` (`FIXATION_LENGTH` sans délai) démarré à l'entrée, relancé quand le regard sort d'un carré de ±25 px autour de son origine, zone remplie sous la dernière position ; arrêt du coloriage = filtres retirés (ancre figée, simple `MOVED` à la reprise) ; clic = remplissage immédiat à la dernière position | `onGaze(rectangle)` + `GazeAnchor`, même Timeline sans délai ; événements ignorés pendant l'arrêt (ancre figée) ; clic par `caregiver().onClick` | Parité |
| colors : jauges `GazeIndicator` (cases, arrêter/reprendre, « + », fermer) | pleines 1 s après la fin ; `start()` n'annule pas cette seconde (une fixation commencée pendant cette seconde est coupée) ; arrêt de fin lancé par un `java.util.Timer`, hors thread FX | même comportement, bizarrerie conservée ; `PauseTransition` sur le thread FX | Parité ; correction (thread FX) |
| colors : cases de couleur | une seule jauge partagée ; case déjà choisie testée à chaque événement (entrée ignorée), sans `setDisable` | identique (`onGaze`, test à chaque événement) | Parité (pas le piège connect4) |
| colors : bouton arrêter/reprendre | deux panneaux superposés inscrits, le caché reste sensible au tracker | identique | Parité |
| colors : 3 s d'attente au lancement (`onGameStarted(3000)`) | racine désactivée : souris bloquée, tracker actif | identique (`root().setDisable`) | Parité |
| colors : couleurs personnalisées | 2ᵉ fenêtre modale ; le tracker atteignait derrière elle le dessin, précédent/suivant, arrêter et les cases ; à la fermeture, le dessin sous le regard reprend au 1ᵉʳ `MOVED` hors des 25 px | `gaze().modal(couche)` : cibles du jeu désactivées pendant la couche ; à la fermeture, le dessin réactivé sous un regard immobile relance une fixation complète (remplissage sous la croix après `FIXATION_LENGTH`) | Écart assumé (correction tracker) ; écart bénin à la fermeture |
| colors : jauge qui suit le regard | triangle sensible au pointeur (pouvait masquer la cible à la souris) | triangle et jauges `mouseTransparent` | Écart assumé (correction, souris) |
| BlooBloop (mascotte, ADR-0016) : mascotte décorative | sans objet | `MascotView` transparente à la souris, jamais cible, jamais de focus ; aucune inscription de regard ; une cible placée sous la mascotte reste atteignable par les deux canaux (`MascotInGameTest`) ; aucun changement de `FxGazeService` | Évolution — validée par le gardien |
| BlooBloop : mascotte interactive (`bindGaze`) | sans objet | une inscription `onGaze` (les pupilles suivent) et une `onDwell` (`DwellSpec` du jeu) sur une zone carrée transparente (`gazeArea`) que les animations (PEEK compris : son découpage est posé sur un groupe qui ne contient pas la zone) ne déplacent ni ne rognent ; seule la zone reçoit la souris (figure `mouseTransparent`) ; fermer l'inscription rend la mascotte décorative (transparente à la souris, yeux au repos) ; mascotte désactivée par le profil (`MASCOT_ENABLED=false`) : aucune inscription, sauf rôle « cible du jeu » (`forGame(ctx, taille, MascotRole.GAME_TARGET)`, affichée quel que soit `MASCOT_ENABLED`) ; ne pas redimensionner pendant une fixation ; libérées par le `GameScope` (`MascotGazeAreaTest`, `MascotInGameTest`) | Évolution — validée par le gardien (réserves levées et testées) |
| BlooBloop Studio (réglages) | sans objet | écran de l'aidant ouvert au clic (confirmation en `GAZE_DRIVEN_CURSOR`), tuiles du menu (`registerDwellArmedAfterLeave`, minutage bouton, clics ignorés en `GAZE_DRIVEN_CURSOR`), sélecteur de couleur absent en `GAZE_DRIVEN_CURSOR` ; suivi du regard en **lecture seule** (`FxGazeService.record()`) ; échantillon invalide ou 1 s sans échantillon : yeux au centre, jamais d'émotion ; seules les clés `MASCOT_*` sont écrites (`EYE_TRACKER` et autres clés conservées) | Évolution (à valider sur TD I-13 et Eye Tracker 5) |
| catchbloobloop (« Attrape BlooBloop ! », ADR-0016) : fixation sur la mascotte | sans objet (nouveau jeu) | mascotte `MascotRole.GAME_TARGET` (affichée même si `MASCOT_ENABLED=false`), une seule inscription pour toute la partie sur sa zone carrée fixe (`setInteractive(true)`, `onGaze` `ChannelGazeHandler`, `onDwell` `DwellSpec.of(FIXATION_LENGTH)`, libérées par le `GameScope`) ; taille fixée avant l'inscription ; jauge à la couleur et à la taille de l'utilisateur, affichée seulement quand la mascotte est attrapable ; fonds (`Scenery`) transparents à la souris, jamais cibles | Évolution — validée par le gardien |
| catchbloobloop : réapparition sous un regard ou un pointeur immobile | sans objet | armement par canal fait par le jeu (`CatchCycle`) : les canaux posés sur la zone sont suivis aussi pendant qu'elle est cachée (opacité 0, toujours vue par le picking et le répartiteur) ; réapparue sous un canal, elle n'est armée qu'une fois **tous** les canaux sortis ; une fixation non armée est ignorée (`repeat = false` : sortir puis revenir). Déplacement au moins 800 ms avant la réapparition, à au moins un tiers de la diagonale (pas de piège `isHover`). **Réserve acceptée temporairement (2026-12-12)** : première apparition (400 ms après le lancement) sous un pointeur immobile : JavaFX signale le survol tard, la mascotte peut être armée puis attrapée sans mouvement (mode souris, une attrape gratuite au début) — à corriger : armer le canal pointeur de la première apparition seulement après un vrai mouvement, test `@Tag("pointer")` | Évolution (réserve à lever) |
| catchbloobloop : vol toutes les 3 attrapes | sans objet | tout le nœud (zone de regard comprise) est déplacé (1,3 s), puis tourné de ±7° pendant le frétillement (1,3 s) : phase `FLYING` désarmée, sans jauge, aucune fixation ne peut aboutir ; à l'atterrissage, armée seulement si aucun canal n'est dessus, sinon après sortie. Mouvement réduit : ni vol ni rétrécissement (simple fondu) | Évolution — validée par le gardien |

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

## 4 ter. Backend FFM optionnel (`TobiiFfmGazeSource`, 2026-12-11)

**Désactivé par défaut.** Activation : `--tobii-backend ffm` (ou `-Dgazeplay.tobii.backend=ffm`). Sans cette option, rien ne change : `EYE_TRACKER=tobii` crée toujours `TobiiJniGazeSource`. Une valeur inconnue garde `jni`.

### Bibliothèque

- **Même binaire que la v1**, lu dans le jar JNI (`lib/tobii/x64/`), avec une somme SHA-256 figée dans `StreamEngineLibrary` :

  | OS | Fichier | Version Stream Engine | SHA-256 |
  |---|---|---|---|
  | Linux x64 | `libtobii_stream_engine.so` | 3.0.4.6031 (`tobii_get_api_version`) | `f801a804…3011c1` |
  | Windows x64 | `tobii_stream_engine.dll` | 2.0.2.2335 (ressource de version de la DLL) | `4b7f6590…35c018` |

- **Emplacement** : extraite dans un dossier propre à la v2, un sous-dossier par somme :
  - Linux : `<user.home>/.local/share/GazePlay/v2/native/tobii-stream-engine/<16 premiers chiffres de la somme>/` ;
  - Windows : `<user.home>\AppData\Local\GazePlay\v2\native\tobii-stream-engine\<…>\`.

  Jamais le dossier courant, jamais `%LocalAppData%\.tobiiStreamEngineForJava`, que la bibliothèque JNI de la v1 réécrit à chaque JVM (ADR-0010). Sous POSIX, les dossiers sont créés en `rwx------` ; un dossier ou un fichier modifiable par un autre compte est corrigé s'il nous appartient, refusé sinon. Un lien symbolique à la place du dossier est refusé. Sous POSIX, la base, le sous-dossier et le fichier doivent appartenir à l'utilisateur courant, et chaque dossier existant de `user.home` (inclus) jusqu'à la base ne doit être ni un lien (sauf `user.home` lui-même), ni modifiable par un autre compte (écriture de groupe tolérée pour le groupe privé du propriétaire) ; ces ancêtres ne sont jamais modifiés. Pas de contrôle d'ACL sous Windows pour l'instant. La somme est vérifiée dans le jar, puis sur disque juste avant le chargement ; un fichier existant différent est remplacé (écriture dans un fichier temporaire puis déplacement atomique).
- Chargement par chemin absolu (`SymbolLookup.libraryLookup`, `Arena.global()`) : la bibliothèque reste chargée jusqu'à la fin de la JVM, car la décharger pendant qu'un thread interne Tobii tourne ferait planter le processus. Tout le reste (handles API et device, souches de callback, mémoire) appartient à des `Arena` confinées fermées à l'arrêt.
- Toute version autre que 2.x ou 3.x est refusée : `tobii_device_create` prend un paramètre `field_of_use` de plus depuis la 4.0.
- Le `.so` Linux garde sa **pile exécutable** (§4 bis) : même avertissement de la JVM qu'avec la v1. On ne le corrige pas : le binaire est figé par sa somme. À régler en passant à une bibliothèque Tobii officielle à jour (ADR-0003, redistribution).

### Signatures C utilisées

Elles sont vérifiées par désassemblage des appels faits par `tobii_jni_stream_engine`, sous Linux comme sous Windows : nombre d'arguments, `NULL` pour l'allocateur et le journal, et décalages 12 et 16 de la position dans `tobii_gaze_point_t`.

```c
tobii_error_t tobii_get_api_version(tobii_version_t* version);              // {int major, minor, revision, build}
tobii_error_t tobii_api_create(tobii_api_t** api, tobii_custom_alloc_t const* alloc, tobii_custom_log_t const* log);
tobii_error_t tobii_api_destroy(tobii_api_t* api);
tobii_error_t tobii_enumerate_local_device_urls(tobii_api_t* api, tobii_device_url_receiver_t receiver, void* user_data);
tobii_error_t tobii_device_create(tobii_api_t* api, char const* url, tobii_device_t** device);
tobii_error_t tobii_device_destroy(tobii_device_t* device);
tobii_error_t tobii_device_process_callbacks(tobii_device_t* device);
tobii_error_t tobii_device_reconnect(tobii_device_t* device);
tobii_error_t tobii_gaze_point_subscribe(tobii_device_t* device, tobii_gaze_point_callback_t cb, void* user_data);
tobii_error_t tobii_gaze_point_unsubscribe(tobii_device_t* device);
char const*   tobii_error_message(tobii_error_t error);
typedef struct { int64_t timestamp_us; tobii_validity_t validity; float position_xy[2]; } tobii_gaze_point_t; // 24 octets
```

`tobii_wait_for_callbacks` n'est pas utilisé : le thread lit l'appareil toutes les 5 ms avec `tobii_device_process_callbacks`, qui n'attend pas. Ainsi, aucun appel ne bloque sans limite, et l'arrêt reste rapide.

### Comportement, comparé au backend JNI

| Point | JNI (défaut) | FFM |
|---|---|---|
| Échantillons | dernière position relue toutes les 10 ms | chaque point du tracker (33 à 90 Hz), appareil lu toutes les 5 ms |
| Conversion | ratios × écran courant (`ScreenGeometry`) | identique, même `sourceId` `tobii` |
| Validité | devinée : `(0,5 ; 0,5)` exact ⇒ absent, position figée 2 s ⇒ regard perdu | drapeau `validity` de Tobii : invalide ⇒ échantillon invalide ; le centre de l'écran est une position comme une autre |
| Tracker absent | `UNAVAILABLE` au premier appel | `UNAVAILABLE` (aucune URL) ; recherche toutes les 2 s ; un échantillon invalide toutes les 100 ms |
| Débranchement | jamais détecté (dernière position figée ⇒ regard perdu) | `CONNECTION_FAILED` ⇒ `UNAVAILABLE`, échantillons invalides (le dwell s'arrête après la grâce de 300 ms), `tobii_device_reconnect` toutes les 2 s, puis `RUNNING` |
| Tracker muet (aucun point pendant 100 ms) | — | échantillon invalide toutes les 100 ms, statut `RUNNING` |
| Bibliothèque introuvable, somme fausse, plateforme non supportée | `UNAVAILABLE` | `UNAVAILABLE`, sans exception ; macOS et ARM : immédiat, sans thread ni chargement |
| Threads | `gazeplay-tobii-poller` + thread natif de la lib | un seul thread démon `gazeplay-tobii-ffm` (chargement, appels, callbacks) |
| `stop()` | connexion Stream Engine jamais fermée | désabonnement, `tobii_device_destroy`, `tobii_api_destroy`, arènes fermées ; rien n'est livré après le retour de `stop()` |
| Jeu 1.x lancé depuis la v2 (ADR-0010) | connexion v2 ouverte mais non lue | connexion v2 **fermée** pendant le jeu 1.x, rouverte au retour : un seul client Stream Engine |

### Vérifié sans matériel (Linux x64, CI)

- `TobiiFfmGazeSourceTest`, avec un faux Stream Engine :
  - suite de contrat `GazeSourceContract` ;
  - conversion multi-écran et validité ;
  - ratios non finis ;
  - tracker muet ou absent, tracker branché plus tard, débranchement puis reconnexion, erreur inattendue ;
  - bibliothèque non chargeable (`StreamEngineException`, `UnsatisfiedLinkError`) ;
  - plateforme non supportée ;
  - redémarrage sans rechargement ;
  - de bout en bout : aucune fixation sans tracker, fixation interrompue par un débranchement ;
  - aucune ressource ouverte après l'arrêt.
- `FfmStreamEngineTest`, avec la **vraie bibliothèque** :
  - extraction, puis chargement depuis le dossier privé (y compris sous le `user.home` redirigé des tests) ;
  - liaison de toutes les fonctions, version 3.0.4.6031 ;
  - aucune URL sans tracker ; `tobii_device_create` sur une URL inexistante renvoie `CONNECTION_FAILED` (5) sans fuite ;
  - source complète sans tracker : `UNAVAILABLE`, échantillons invalides seulement, aucun handle ouvert et thread terminé après `stop()` ;
  - disposition de `tobii_gaze_point_t`.
- `StreamEngineLibraryTest` :
  - sommes des binaires du jar ;
  - dossier `rwx------` nommé d'après la somme ;
  - réutilisation d'un fichier identique, remplacement d'un fichier modifié ;
  - refus d'une somme fausse, d'une ressource absente, d'un lien symbolique ;
  - correction d'un dossier modifiable par tous.
  - refus d'un lien ou d'un dossier modifiable par tous entre `user.home` et le binaire (ancêtre laissé intact).

### À vérifier sur matériel avant de basculer le défaut (protocole §4 avec `--tobii-backend ffm`)

1. **Windows x64** (DLL 2.0.2, jamais exécutée par ces tests) et **Linux x64** : le journal affiche `Tobii Stream Engine <version> loaded (FFM backend)` puis `Tobii eye tracker connected: <url>`. Aucun avertissement de somme ni de dossier.
2. Le pointeur de regard suit l'œil aux 4 coins et au centre, sur l'écran principal puis sur l'écran secondaire. Il est à la même place qu'avec `--tobii-backend jni` : mêmes ratios, pas d'inversion d'axe, pas de décalage.
3. **Validité** : yeux fermés ou regard détourné, les points arrivent-ils avec `validity = INVALID` ou cessent-ils d'arriver ? Les deux cas sont gérés ; consigner lequel se produit. Une fixation volontaire de 5 s ne doit déclencher aucun faux « regard perdu ».
4. Fréquence réelle des points (4C ≈ 90 Hz, ET5 ≈ 33 Hz) et charge CPU du thread `gazeplay-tobii-ffm` : moins de 2 % d'un cœur.
5. **Débranchement** en cours de partie : alerte, la cible regardée est quittée en moins d'une demi-seconde. **Rebranchement** : reprise sans relancer GazePlay. Faire de même en arrêtant puis redémarrant le service Tobii (`Tobii Service` sous Windows, `tobiiusbservice` sous Linux).
6. **Démarrage sans tracker**, puis branchement : le tracker est détecté en 2 s environ.
7. **Jeu 1.x lancé depuis le menu** (ADR-0010) : la v2 se déconnecte, le jeu 1.x lit le tracker avec la JNI, la v2 se reconnecte au retour.
8. **Deux instances** : GazePlay 1.x lancé à part, puis la v2 en FFM. Les deux reçoivent-elles le regard ? Une erreur `CONFLICTING_API_INSTANCES` ou `TOO_MANY_SUBSCRIBERS` éventuelle doit être consignée.
9. **Arrêt de l'application** : pas de blocage à la fermeture, pas de plantage natif, pas de fichier `hs_err_pid*.log`.
10. **Windows** : la DLL est chargée depuis `%USERPROFILE%\AppData\Local\GazePlay\v2\native\…` (Process Explorer), jamais depuis `.tobiiStreamEngineForJava`. Une seconde instance de la v2 lancée en même temps réutilise le fichier verrouillé sans erreur.
11. **Dossier d'extraction sous Linux** : le contrôle du propriétaire et des ancêtres (`StreamEngineLibrary`) refuse aujourd'hui `~/.local` ou `~/.local/share` en lien symbolique (dotfiles gérés par stow, `.local` sur un autre disque), un home NFSv4 dont le propriétaire apparaît en `nobody`, et un dossier de la chaîne modifiable par un groupe dont le nom diffère de l'utilisateur. Tester ces trois cas. Avant de basculer le défaut : assouplir ce qui est légitime, et afficher la cause à l'utilisateur, pas seulement dans le journal (aujourd'hui : avis générique « tracker indisponible », pas de repli JNI).
12. Consigner les résultats dans `docs/refonte/validation/<version>.md`, en précisant le backend.


**Ajouts après la relecture du gardien (2026-12-11)** — verdict : OK pour la fusion (défaut `jni` inchangé), RISQUE pour l'activation tant que le matériel n'a pas validé :
- un tracker connecté mais muet plus de 10 s (au moins 1 s) passe `UNAVAILABLE` (l'utilisateur est prévenu) au lieu de rester `RUNNING` ;
- après 5 reconnexions échouées, l'API est recréée et les appareils énumérés à nouveau (tracker remplacé par un autre) ;
- vérifications matérielles supplémentaires :
  1. clignements et pertes de suivi de 0,3 à 1 s pendant une fixation, comparés entre `ffm` et `jni`, et valeur de x/y des points invalides (la JNI ignore la validité Tobii, la FFM l'applique : une fixation peut s'interrompre après 300 ms d'invalidité) ;
  2. sous Windows, avec la DLL 2.0.2, débrancher l'USB alors que le service Tobii tourne : `CONNECTION_FAILED`, ou bien silence puis alerte au bout de 10 s ;
  3. remplacer un 4C par un ET5 sans relancer GazePlay ;
  4. Linux avec glibc ≥ 2.41 : `dlopen` refuse le `.so` 3.0.4, qui exige une pile exécutable. Les deux backends doivent passer `UNAVAILABLE` avec une alerte, sans planter ;
  5. Windows en HiDPI à 125 % et 150 %, avec plusieurs écrans : même position qu'avec `jni`.
- **ne pas faire du backend FFM le défaut** avant que ces vérifications soient consignées dans `docs/refonte/validation/`.

## 5. Natifs et licences

- Les binaires `tobii_stream_engine` sont distribués par Tobii sous licence propre : vérifier les conditions de redistribution avant de changer de mode de distribution (ADR-0003).
- Emplacement : `app/lib/native/<os>-<arch>/`, chargés par chemin absolu depuis le dossier d'installation, jamais depuis le répertoire courant ni un dossier inscriptible par tous. En attendant le packaging, le backend FFM extrait le binaire du jar JNI dans un dossier privé de la v2, avec vérification SHA-256 (§4 ter).
- Linux : installation des pilotes/règles udev par le paquet `.deb`/`.rpm` (post-install) ou documentée ; plus de script interactif au lancement, plus de `chmod 777`.
