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
| `gaze()` | `onDwell(node, action)`, `onDwell(node, DwellSpec, action)`, `onGaze(node, handler)` (coordonnées locales) — souris **et** eye-tracker, jamais de `MouseEvent` pour l'interaction |
| `keyboard()` | `onKey(KeyCode, pressed -> …)` : appuis (répétés tant que la touche est tenue, comme JavaFX) et relâchements, depuis la scène de la zone de jeu quel que soit le focus, en suivant la zone si elle change de scène ; **la touche de sortie `QUIT_KEY` n'est jamais transmise** ; événements non consommés ; libéré à la fin du jeu |
| `assets()` | `image(path)`, `image(path, w, h)` (décodage à la taille utile), `url(path)` — cache limité à la session |
| `audio()` | `play(path)` : `AudioClip` décodé une fois, volume des effets de l'utilisateur |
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

## 6. Compatibilité ascendante pendant la migration

`platform/legacy-bridge` (ADR-0010) liste dans le menu v2 les jeux v1 pas encore portés et les lance avec la distribution 1.x installée, dans leur propre processus, exactement comme la v1 lançait chaque jeu. Le regard de ces jeux est donc celui de la v1. Un jeu porté (même `legacyName`) disparaît automatiquement de cette liste. Les jeux sont ensuite portés un par un (`game-porter`).
