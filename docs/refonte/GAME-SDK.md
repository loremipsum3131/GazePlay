# SDK de jeu — contrat cible

> Objectif : **ajouter un jeu = créer un dossier `games/<id>/` avec 1 fichier de build, 1 classe, ses ressources. Rien à modifier ailleurs.**

## 1. Avant / après

| Étape | v1 | v2 |
|---|---|---|
| Déclarer le jeu | `XxxGameSpecSource` + `XxxGameLauncher` (4 méthodes, dont une à 8 paramètres) + `XxxStats` + générateur de variantes | une classe annotée `@GazePlayGame` |
| Enregistrer | nom de fichier contenant `SpecSource` scanné par Gradle | processeur d'annotations → `META-INF/services` |
| Vignette | entrée dans `ThumbnailImage` (cœur) + image dans `gazeplay-core` | `v2/games/<module>/src/main/resources/games/<id>/thumbnail.jpg` |
| Traductions | ligne dans `multilinguism.csv` (cœur) | `games/<id>/src/main/resources/games/<id>/i18n/messages_<lang>.properties` |
| Écran de variantes | `if (nameCode.equals(...))` dans `GameVariantDialog` (onglets compris) | généré depuis les métadonnées de l'enum de variantes ; onglets = `GroupedVariant` |
| Nettoyage | `dispose()` manuel (12 vides aujourd'hui) | automatique via `GameScope` |
| Regard + souris | double enregistrement `GazeEvent` / `MouseEvent` | `ctx.gaze().onDwell(node, action)` — souris et eye-tracker gérés par la plateforme (deux canaux, comme v1) |
| Bouton à jauge | `ProgressButton` + `assignIndicatorUpdatable` | `new ProgressButton(ctx, image)` + `arm(action)` (SDK) |
| Clavier, boucle de jeu | filtres sur la scène, `AnimationTimer` brut | `ctx.keyboard().onKey(...)`, `ctx.scope().everyFrame(...)` |

## 2. Structure d'un module de jeu

> État : **implémenté** (phase 3, 2026-12-11) dans `v2/platform/sdk`, `sdk-processor`, `sdk-testkit`, `core`. Jeu de référence : `v2/games/bubbles`.

```
v2/games/bubbles/
├── build.gradle.kts                       plugins { id("gazeplay.game") }
└── src/
    ├── main/java/net/gazeplay/games/bubbles/
    │   ├── BubblesGame.java               point d'entrée annoté @GazePlayGame
    │   ├── BubblesVariant.java            enum de variantes
    │   ├── Bubble.java                    nœuds et animations JavaFX
    │   └── logic/BubbleMotion.java        logique pure, sans JavaFX, testée
    ├── main/resources/games/bubbles/
    │   ├── thumbnail.jpg                  ≤ 300 Ko (vérifié au build), ≤ 640 px conseillé
    │   ├── i18n/messages.properties       anglais : game.name, game.description (obligatoires), variant.<NOM>
    │   ├── i18n/messages_<langue>.properties   UTF-8 (extraits du CSV v1 par scripts/i18n/extract-from-csv.py)
    │   ├── images/…  sounds/…
    └── test/java/…                        logique (test) + GameHarness (fxTest)
```

- Un module peut déclarer **plusieurs jeux** : leurs identifiants valent le nom du module ou commencent par `<module>-` (ex. `bubbles`, `bubbles-portrait`). Chaque jeu a ses ressources sous `games/<id>/`. Un jeu secondaire peut déclarer `sharesResourcesWith = "<module>"` : ce qui manque dans son dossier est alors cherché dans `games/<module>/` (images, sons, noms des variantes), sans copie. Le processeur vérifie que c'est bien le module, ce qui interdit d'emprunter les ressources d'un autre module. Chaque jeu garde sa vignette et son `messages.properties` avec `game.name` et `game.description`.
- Rien d'autre à modifier : `settings.gradle.kts` inclut tout dossier de `v2/games/` contenant un `build.gradle.kts`, l'application ajoute tous les modules de jeux à son classpath, le processeur d'annotations génère l'enregistrement.

## 3. API (implémentée)

```java
@GazePlayGame(id = "bubbles", legacyName = "ColoredBubbles",   // legacyName : nom v1 (stats, --game v1)
    category = GameCategory.ACTION_REACTION, variants = BubblesVariant.class)
// plusieurs catégories et ordre v1 du menu :
// category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS}, priority = 0, absolutePriority = 0
public final class BubblesGame implements Game<BubblesVariant> {

    @Override
    public void start(GameContext ctx, BubblesVariant variant) {
        Circle bubble = new Circle(40);
        ctx.root().getChildren().add(bubble);
        DwellRegistration dwell = ctx.gaze().onDwell(bubble, () -> {    // FIXATION_LENGTH de l'utilisateur
            ctx.audio().play("sounds/blop.mp3");
            ctx.stats().goalReached();
        });
        progressArc.lengthProperty().bind(dwell.progressProperty().multiply(-360));   // jauge
        Timeline travel = ctx.scope().animate(new Timeline());          // arrêtée à la sortie du jeu
    }
}
```

| `GameContext` | Rôle |
|---|---|
| `root()`, `widthProperty()`, `heightProperty()` | zone de jeu (déjà dimensionnée quand `start` est appelé ; vidée à la sortie) |
| `gaze()` | `onDwell(node, action)`, `onDwell(node, DwellSpec, action)`, `onGaze(node, handler)` (coordonnées locales) — souris **et** eye-tracker, jamais de `MouseEvent` pour l'interaction ; `onGaze(node, (canal, type, x, y) -> …)` (`ChannelGazeHandler`) : mêmes événements avec leur canal `GazeChannel.EYE_TRACKER` / `POINTER`, pour les jeux v1 qui traitaient `GAZE_MOVED` et `MOUSE_MOVED` différemment (room, draw) ; `modal(couche)` : couche **modale** pour le regard (ci-dessous) |
| `keyboard()` | `onKey(KeyCode, pressed -> …)` : appuis (répétés tant que la touche est tenue, comme JavaFX) et relâchements, depuis la scène de la zone de jeu quel que soit le focus, en suivant la zone si elle change de scène ; **la touche de sortie `QUIT_KEY` n'est jamais transmise** ; événements non consommés ; libéré à la fin du jeu |
| `assets()` | `image(path)`, `image(path, w, h)` (décodage à la taille utile), `url(path)` — cache limité à la session |
| `audio()` | `play(path)` : `AudioClip` décodé une fois, volume des effets de l'utilisateur ; `note(programme, touche)` : note MIDI General MIDI du synthétiseur logiciel du JDK (pianosight), vélocité v1 (100) au volume des effets, relâchée après 2 s, synthétiseur ouvert en arrière-plan à la première note et fermé à la fin du jeu, muet sans périphérique son ; `pauseBackgroundMusic()` : musique de fond de l'application en pause jusqu'à la fin du jeu (soundsoflife, whereisit « sons ») — la v2 ne joue pas encore de musique de fond : sans effet pour l'instant |
| `caregiver()` | actions de l'aidant, **au clic seul**, jamais nécessaires au joueur : `onClick(node, action)` (bouton principal, sans déplacement ; ignoré pendant 400 ms après le lancement et toujours avec `GAZE_DRIVEN_CURSOR`, comme les tuiles du menu) ; `chooseImage(titre, l, h, image -> …)` (sélecteur de fichier du système, PNG/JPEG/GIF/BMP, décodé en arrière-plan à la taille utile, mêmes garde-fous que `userImages`) ; `chooseFile(titre, type, extensions, octets -> …)` (16 Mo au plus) ; `saveImage(titre, nomProposé, image, ok -> …)` (colors « enregistrer » : sélecteur d'enregistrement du système, PNG écrit **exactement** à l'endroit choisi, en arrière-plan et de façon atomique ; 4096 × 4096 pixels au plus) ; `print(image | nœud, ok -> …)` (colors « imprimer » : imprimante cherchée en arrière-plan, boîte de dialogue d'impression **modale** sur le thread FX — le jeu continue derrière, l'aidant met le joueur en pause —, page imprimée en arrière-plan, image ajustée à la page, proportions gardées ; un nœud est photographié d'abord) — sélecteurs et impression **uniquement depuis une action `onClick`** (`IllegalStateException` sinon : une fenêtre ouverte au regard ne se fermerait pas au regard) ; fichier choisi lu, jamais copié |
| `storage()` | `load(clé, texte -> …)`, `save(clé, texte)` : petits textes conservés pour le profil d'une partie à l'autre, dans `<profil>/data/<id>/<clé>.txt` (ADR-0014), en arrière-plan et dans l'ordre, écriture atomique, fichier corrompu lu comme vide ; `loadV1Statistics(dossier, fichier)` relit en lecture seule un fichier v1 de `<profil>/statistics/` (meilleurs scores de biboulejump et space) ; images : `saveImage(clé, image)` (`<clé>.png`), `loadImage(clé, l, h, image -> …)`, `loadV1Image(cléDeRéglage, l, h, image -> …)` (lecture seule du chemin `COLORS_DEFAULT_IMAGE` du profil, accepté seulement dans `<profil>/data/`) — ADR-0014, ajout du 2026-12-12 |
| `variantNumber()` | nombre choisi avec la variante (`NumberedVariant`, ci-dessous), sa valeur par défaut si le jeu est lancé autrement (`--game`) |
| `variantFolder()` | dossier de l'utilisateur choisi avec la variante (`UserFolderVariant`, ci-dessous) ; vide si le jeu a été lancé autrement (`--game`) |
| `userFiles(dossier)` | lecture seule de `FILE_DIR/<dossier>/` (gazeplayEval : `evals`) : `list(chemin, noms -> …)`, `readText(chemin, texte -> …)` (UTF-8, 1 Mio), `image(chemin, l, h, image -> …)` (PNG/JPEG/GIF/BMP, 16 Mio, décodée à la taille utile), `sound(chemin, son -> …)` (WAV/MP3/M4A, 16 Mio, `play()`/`stop()` au volume des effets, arrêtés en fin de partie) ; tout en arrière-plan, résultat sur le thread FX ; chemins relatifs de noms `UserFiles.NAME_PATTERN` (accents et espaces admis, ni `..`, ni nom caché, 4 niveaux), aucun lien sous `FILE_DIR`, rien n'est jamais écrit |
| `report()` | `save(lignes, résultat -> …)` : rapport de résultats en CSV à côté des statistiques du profil (gazeplayEval ; ADR-0015) — `SAVED`, `NOT_RECORDED` (`STATS_RECORDING = none`) ou `FAILED` ; **jamais d'identité** dans un rapport |
| `userImages(dossier)` | images choisies par l'utilisateur dans `FILE_DIR/images/<dossier>` (ex. `portraits`), sinon images par défaut de GazePlay ; `random(w, h)` décode à la taille utile ; lecture seule |
| `translations()` | `text(key, args…)` : bundle du jeu, puis bundle commun ; repli anglais (jamais la langue système) ; clé manquante affichée `!clé!`. `inAllLanguages(key)` : la clé dans chacune des 21 langues de GazePlay qui la définit (anglais d'abord, jamais de repli), pour une mise en page commune à toutes les langues (flowerofnumbers) |
| `settings()` | `Settings` : fixation, vitesse d'animation, volumes, fond (activé, style), taille des éléments, langue, jauges (`PROGRESS_BAR_COLOR`/`SIZE`), durée des questions (`QUESTION_LENGTH`, 5 s), question reposée après une erreur (`QUESTION_REASKED_ON_FAIL`, oui), nom de l'utilisateur (`USER_NAME`, vide sans nom) — mêmes clés et défauts que v1 |
| `stats()` | `addGoalsToReach(n)`, `goalReached()`, `mistake()` (v1 `incrementNumberOfMistakes`), `goalsReachedProperty()` — enregistrés avec le regard et sauvegardés en fin de partie (ADR-0011) |
| `scope()` | `animate`, `listen`, `after(delay, action)`, `everyFrame(now -> …)` (boucle `AnimationTimer` démarrée, temps de la frame en ns, arrêtée à la sortie ; renvoie un `FrameLoop` : `pause()`/`resume()` pour la suspendre, `resume()` sans effet après la sortie ; une exception du rappel est journalisée une fois et arrête la boucle), `onClose` — tout est libéré à la sortie, en ordre inverse |
| `random()` | générateur initialisé par une graine (rejouabilité) |
| `celebrate(then)`, `celebrate(delay, then)` | transition de victoire v1 (`playWinTransition`) : confettis, « Bravo » qui grossit, applaudissements si `REWARD_SOUND_ENABLED`, ≈ 7 s puis `then` ; un 2ᵉ appel pendant la transition est ignoré, comme en v1 |
| `endRound()` | fin de manche (v1 `showRoundStats`) : l'application propose « Rejouer » (nouvelle partie, comme le bouton « continuer » v1) ou « Menu », au regard ou au clic — en attendant l'écran de statistiques (phase 5) |
| `endGame()` | retour au menu (différé) |

**Piège v1** : `assignIndicator(handler, 0)` (fixation 0) déclenche **immédiatement** à l'entrée (la timeline JavaFX de durée nulle ignore son délai) ; se porte avec `ctx.gaze().onGaze(node, …)` sur `ENTERED`.

**Minutage des fixations** (`DwellSpec`) : `DwellSpec.of(fixation)` = v1 `GazeIndicator` ; `DwellSpec.button(fixation)` = v1 `ProgressButton`/`ProgressPortrait` (300 ms puis la fixation) ; `new DwellSpec(délai, fixation, répéter)` pour les cas particuliers. Reproduire exactement le minutage v1 du jeu porté.

**Bouton à jauge v1** (`ProgressButton`, SDK) : reproduit `net.gazeplay.components.ProgressButton` avec `assignIndicatorUpdatable`. `new ProgressButton(ctx, image)` crée un `StackPane` (disque gris clair de rayon 0, contenu, jauge `ProgressIndicator`) ; `disc()` se règle ou se lie comme `getButton()` v1 (le rendre invisible si le jeu v1 le faisait) ; `arm(action)` : minutage `DwellSpec.button` (300 ms puis la fixation, une fois par visite), jauge à 0,5 d'opacité **dès l'entrée**, taille `rayon × PROGRESS_BAR_SIZE / 50` recalculée à l'entrée, couleur `settings().progressBarStyle()`, masquée à la sortie et au déclenchement (avant l'action) ; entre deux entrées, la jauge suit `2 × rayon` comme le `init` v1. Zone de détection : la boîte du `StackPane`. `disarm()` retire les inscriptions (sinon libérées à la fin du jeu). Utilisé par opinions, spotthedifferences, rockpaperscissors, flowerofnumbers, magicpotions.

**Catégories et ordre du menu** : `category` accepte une ou plusieurs catégories (`category = {A, B}` ; la v1 en déclarait jusqu'à 4) ; la première est la catégorie principale ; le processeur refuse une liste vide ou une catégorie répétée. Le menu affiche le jeu dans **chacune** de ses catégories. Dans une catégorie, jeux v2 et jeux 1.x du pont sont triés comme `GameSummaryComparator` v1 : `absolutePriority` décroissante, puis `priority` décroissante, puis nom traduit (`MenuOrder`). Reprendre au portage les catégories, `priority` et `absolutePriority` du `GameSummary` v1.

**Groupes de variantes** (onglets v1 de `GameVariantDialog`) : l'enum de variantes implémente `GroupedVariant` et renvoie le groupe de chaque variante (`"CLASSIC"`, `"IMAGE_SHRINK"`…, lettres, chiffres, `_`). L'écran des variantes montre alors les groupes, dans l'ordre de leur première variante, puis les variantes du groupe choisi (le premier à l'ouverture). Les groupes se choisissent comme les tuiles : fixation au minutage bouton armée après sortie (`registerDwellArmedAfterLeave`), clic sauf en mode `GAZE_DRIVEN_CURSOR` ; le groupe affiché n'est pas sélectionnable. Libellé : texte `group.<GROUPE>` du jeu (extrait du CSV v1 : `Classic`, `Dynamic`, `Niveau1-5`…), sinon le nom en minuscules. Le libellé d'une variante n'a plus à répéter son groupe. Appliqué à egg (+ personnalisé), memory (6 jeux), ninja, rockpaperscissors, rushhour (niveaux 1-5, 6-11… 30-33) et whereisit (animal, couleur, drapeau, lettre, forme, son), comme la v1.

**Nombre choisi avec la variante** (v1 trainSwitches : nombre de trains saisi dans un champ texte de `GameVariantDialog`) : l'enum de variantes implémente `NumberedVariant` et `number()` renvoie un `VariantNumber(clé, min, max, défaut)` pour les variantes qui en prennent un (`null` sinon) ; toutes les variantes d'un jeu qui en prennent un prennent **le même** (vérifié par `GameDescriptor`). L'écran des variantes affiche, au-dessus des variantes du groupe si l'une d'elles en prend un, le libellé `number.<clé>` du jeu, une tuile « − », la valeur et une tuile « + » : clic, ou fixation au minutage bouton armée après sortie qui **se répète** tant que le regard reste (un pas par `FIXATION_LENGTH`), bornes respectées. Valeur gardée pour « Rejouer » et jusqu'à la fermeture de l'application (pas écrite sur disque) ; le jeu la lit avec `ctx.variantNumber()`. Choix plutôt qu'un champ texte : sélectionnable au regard, sans clavier, sans saisie invalide. Non enregistrée dans les statistiques (le format ADR-0011 n'a que le nom de la variante).

**Canal du regard** (`GazeChannel`) : réservé aux jeux v1 qui réagissaient différemment aux deux canaux. room : rotation de 0,25° par `MOUSE_MOVED`, 0,1° par `GAZE_MOVED` ; draw : chaque point souris, un échantillon tracker sur cinq. Le canal est celui de l'inscription d'où vient l'événement (gestionnaire `MOUSE_*` du nœud ou cible du répartiteur du tracker) : aucun changement de `FxGazeService`, des coordonnées ni de la répartition, tests de non-régression `FxGazeServiceTest` (dont `fxPointerTest`). Tout le reste du SDK traite les deux canaux de la même façon.

**Couche modale** (colors : couleurs personnalisées ; v1 : une 2ᵉ fenêtre modale ouverte au regard). Pas de nouvelle fenêtre : le jeu construit une superposition dans sa zone de jeu avec les API existantes, et `ctx.gaze().modal(couche)` la rend modale pour le regard.

```java
Pane couche = new Pane(palette, fermer);                  // fond qui couvre la zone : le pointeur n'atteint plus le jeu
couche.setBackground(new Background(new BackgroundFill(Color.color(0, 0, 0, 0.5), null, null)));
ctx.root().getChildren().add(couche);                     // ajoutée en dernier, au-dessus du jeu
ctx.gaze().onDwell(fermer, () -> { modale.close(); ctx.root().getChildren().remove(couche); });
modale = ctx.gaze().modal(couche);                        // les cibles hors de la couche sont désactivées
```

Pourquoi une API : comme en v1, le **tracker atteint toutes les cibles sous le regard**, quel que soit ce qui est dessiné au-dessus, et seul le drapeau `disable` **propre** à la cible l'arrête (désactiver un parent ne suffit pas, GAZE-COMPAT §2 ter). Une superposition seule laisserait donc une fixation choisir une cible cachée derrière elle. `modal(couche)` désactive (`setDisable(true)`) chaque cible inscrite par le jeu hors de la couche et qui n'en est pas un ancêtre (désactiver la zone de jeu suivie par le regard désactiverait la couche elle-même), y compris celles inscrites pendant que la couche est ouverte, et la réactive à la fermeture si elle est encore désactivée (si une autre couche ouverte la couvre encore, c'est la fermeture de celle-ci qui la réactive). Une cible déjà désactivée à l'ouverture le reste. Règles pour le jeu : ne pas changer le `disable` des cibles couvertes pendant la couche (une désactivation faite entre-temps n'est pas conservée : la faire après la fermeture) ; placer les cibles de la couche dans la couche **avant** `modal()` ; une couche imbriquée doit **descendre** de la précédente (une couche sœur verrait ses cibles désactivées). Aucun changement de `FxGazeService`. Une cible réactivée sous un regard immobile démarre sa fixation, comme toute cible réactivée (GAZE-COMPAT §2 bis) ; les contrôles JavaFX désactivés prennent l'apparence « désactivé ».

**Variantes des dossiers de l'utilisateur** (gazeplayEval : une variante par dossier de `FILE_DIR/evals/`) : les variantes restent une enum ; une constante qui implémente `UserFolderVariant` et renvoie un dossier (`"evals"`, motif `[A-Za-z0-9_-]{1,64}`) est remplacée sur l'écran des variantes par **une tuile par sous-dossier** de `FILE_DIR/<dossier>/`, au nom du sous-dossier, triées, listées **par l'application en arrière-plan** à l'ouverture de l'écran (jamais par le code du jeu ; noms `UserFiles.NAME_PATTERN`, liens ignorés, 200 au plus). Sans sous-dossier, l'écran dit où en mettre. Le jeu lit le choix avec `ctx.variantFolder()` et ses fichiers avec `ctx.userFiles("evals")`. Même s'il n'a qu'une variante, un tel jeu passe par l'écran des variantes. Choix gardé pour « Rejouer » ; les statistiques enregistrent le nom de la constante (le nom du dossier, choisi par l'utilisateur, n'y figure pas). Une variante ne peut pas prendre à la fois un dossier et un nombre (vérifié par `GameDescriptor`). **`ctx.variantFiles()`** lit directement le dossier choisi (chemins relatifs à lui ; mêmes règles que `userFiles`). **Dossier v1** (WhereIsIt personnalisé : `WHERE_IS_IT_DIR`) : `legacyFolderSetting()` nomme un réglage v1 du profil (motif `GameStorage.V1_SETTING_PATTERN`) contenant le chemin absolu d'un dossier ; s'il existe, il est proposé en **première tuile** (à son nom) et c'est le dossier de `variantFiles()` quand le jeu est lancé sans choix (`--game`). Lu seulement, comme `FILE_DIR` : le dossier peut être n'importe où sur l'ordinateur et être un lien, rien en dessous ne peut l'être ; chemins réseau et de périphérique (`\\hôte\partage`, `//hôte/partage`, `\\?\`, `\\.\`) et racine d'un volume refusés sans jamais être contactés ; son existence est testée hors du fil des données de jeu ; son chemin n'est jamais journalisé (les journaux ne citent que des noms de fichiers et des classes d'exception). `UserFiles` répond toujours au jeu, même en cas d'échec imprévu (résultat vide) ; `readLegacyText` lit l'UTF-8 ou, à défaut, le Windows-1252 (fichiers « ANSI » d'Excel) ; les images sont décodées depuis les octets lus une seule fois (sans suivre de lien) ; les sons sont limités à 4 Mo (`MAX_SOUND_BYTES`) et revérifiés après chargement.

**Reste à faire pour porter colors et gazeplayEval** (le SDK couvre leurs besoins de fichiers, d'impression et de rapport ; ces points sont des écarts ou du travail de portage) :

- colors : la palette personnalisée v1 (`CustomColorPicker`, 2ᵉ fenêtre) devient une couche modale ; la clé de stockage sera `v2-last-image` (ADR-0014) ; les boutons « charger / enregistrer / imprimer » passent par `caregiver().onClick` (indisponibles avec `GAZE_DRIVEN_CURSOR`, comme le reste des actions de l'aidant) ; le pot de peinture (remplissage par zone) reste du code du jeu (`WritableImage`).
- gazeplayEval : lecture de `config.json` par le jeu (pas de JSON dans le SDK : un petit lecteur dans le jeu, ou un lecteur commun à décider) ; les réglages v1 propres aux évaluations (`TRANSITION_TIME`, `DELAY_BEFORE_SELECTION_TIME`, `QUESTION_TIME_ENABLED`, `QUESTION_TIME`, `COLUMNAR_IMAGES_ENABLED`, `FEEDBACK`) ne sont **pas encore** dans `Settings` ; touches X / C / V de l'évaluateur par `ctx.keyboard()` ; sons communs `bip.wav` et `seeTwoImages.wav` à embarquer dans le jeu ; fusion avec gazeplayEvalTest (une variante fixe « Test » avec ses ressources du classpath, sans rapport).
- **Écarts assumés** (non nécessaires au fonctionnement de l'évaluation) : le limiteur de score et de temps v1 (`startScoreLimiter`/`startTimeLimiter`, réglages `LIMITER_*`, appliqués à tous les jeux v1 via `updateScore`) n'existe pas en v2 ; une évaluation se termine de toute façon après son dernier item. Les zones d'intérêt (`TargetAOI`, écran « AOI » des statistiques v1) ne sont pas enregistrées : le rapport donne les résultats item par item et la trace du regard (ADR-0011) reste disponible en mode `full`.

**MIDI** (pianosight) : un jeu ne dépend que du SDK et du JDK/JavaFX. Il **peut** utiliser `javax.sound.midi` pour **lire** un fichier MIDI (`MidiSystem.getSequence`, `Sequence`, `ShortMessage` : données pures, module `java.desktop`, déjà dans l'image jlink). En revanche, il ne doit **pas** ouvrir de périphérique MIDI lui-même : `Synthesizer.open()` est bloquant (ouvre la sortie son, interdit sur le thread FX), il faudrait un thread et une fermeture en fin de partie. Il passe donc par `ctx.audio().note(…)`. Le fichier MIDI choisi par l'aidant arrive par `caregiver().chooseFile(…, List.of("mid", "midi"), octets -> MidiSystem.getSequence(new ByteArrayInputStream(octets)))`.

**Mascotte BlooBloop** (`net.gazeplay.sdk.mascot`, ADR-0016) : `MascotView mascot = MascotView.forGame(ctx, 240)` (préférences du profil `ctx.settings().mascot()` : couleur, taille, halo, contour épais, mouvement réduit ; cachée si le profil l'a désactivée ; libérée à la fin du jeu). `setEmotion(Emotion.HAPPY)`, `play(MascotAnimation.CELEBRATE, then)`, `lookAt(xScène, yScène)` / `lookAtCentre()`, `pointAt(x, y)`. Décorative par défaut (jamais cible de regard, transparente à la souris) ; `mascot.bindGaze(ctx.gaze(), DwellSpec.of(ctx.settings().fixationLength()), action)` la rend interactive (survol : les yeux suivent ; fixation complète : action). Jamais d'émotion négative pour sanctionner un échec ou une absence de réponse ; rien ne bouge sans appel explicite. Salutation : `mascot.greet(ctx, () -> …)` au début du jeu (« Bonjour Alex ! » si le profil l'a choisie avec `MASCOT_GREETING`, sinon `then` tout de suite) ; `say(texte, ctx.audio(), then)` pour une autre phrase (bulle + babil MIDI, aucun mot prononcé). Aucun jeu ne l'utilise encore : intégration pilote après validation du Studio.

**Animations** : enregistrer une animation durable **une seule fois** et la réutiliser (`getKeyFrames().setAll(...)`, `playFromStart()`) ; en enregistrer une nouvelle à chaque mouvement ferait grossir le scope pendant toute la partie.

## 4. Validation à la compilation et au build

- `sdk-processor` (erreur de compilation) : classe non `public final`, non top-level, n'implémentant pas `Game`, sans constructeur public sans argument ; id invalide, dupliqué ou ne correspondant pas au module.
- `verifyGameResources` (tâche Gradle, dans `check`) : vignette présente et ≤ 300 Ko, `messages.properties` avec `game.name` et `game.description`, pour chaque jeu du module.

## 5. Tests fournis (`sdk-testkit`)

```java
@Tag("fx")   // JavaFX 25 n'a pas de plateforme headless : tâche fxTest, affichage requis (xvfb-run en CI)
class BubblesGameSmokeTest {
    @ParameterizedTest @EnumSource(BubblesVariant.class)
    void lookingAtABubblePopsIt(BubblesVariant variant) {
        try (GameHarness h = GameHarness.launch(BubblesGame.class, variant, FAST_SETTINGS)) {
            h.fixate(h.find(n -> n.getStyleClass().contains("bubble")), Duration.ofMillis(1500));
            assertThat(h.goalsReached()).isPositive();
        }   // close() vérifie : scope vide, aucune cible de regard, aucun nœud, jeu récupérable par le GC
    }
}
```

Options du harnais (`GameHarness.launch(jeu, variante, réglages, Options.DEFAULT.with…)`) : `withVariantNumber(n)`, `withChosenFile(chemin)` (fichier renvoyé par tout sélecteur, d'ouverture comme d'enregistrement ; sans lui, sélecteur annulé, jamais la vraie fenêtre), `withProfileDirectory(dossier temporaire)` (`storage()` écrit réellement `data/<id>/<clé>.txt` et `.png` ; sans lui, en mémoire), `withGazeDrivenCursor()`, `withFilesDirectory(dossier temporaire)` (`FILE_DIR` de `userFiles` et `userImages`), `withVariantFolder(nom)`, `withLegacyVariantFolder(dossier temporaire)` (dossier v1 choisi sur l'écran des variantes), `withoutPrinter()` (sinon une imprimante simulée accepte toutes les pages, jamais une vraie). Simulation : `pointer(filtre, type, x, y)` (canal `POINTER` sans bouger le vrai pointeur), `click(filtre)`, `fileDialogs()`, `printDialogs()`, `printedPages()`, `reports()` (rapports gardés en mémoire).

## 6. Compatibilité ascendante

Tous les jeux v1 sont portés : le pont `platform/legacy-bridge` (ADR-0010), qui lançait les jeux non portés avec la distribution 1.x dans leur propre processus, est **retiré** depuis le 2026-12-12 (décision de l'utilisateur). « WhereIsIt personnalisé », seul resté sans jeu v2 au retrait, est porté depuis (`whereisit-custom`). La compatibilité tient désormais au `legacyName` : `--game <nom v1>` lance le jeu v2 correspondant, et les statistiques sont rangées sous ce nom, à côté de celles de la 1.x. Les réglages, profils, statistiques et données de jeu v1 restent lus (et les réglages écrits) dans le même dossier `~/GazePlay` : la 1.x et Rebond cohabitent sur la même machine.
