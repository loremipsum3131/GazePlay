# SDK de jeu — contrat cible

> Objectif : **ajouter un jeu = créer un dossier `games/<id>/` avec 1 fichier de build, 1 classe, ses ressources. Rien à modifier ailleurs.**

## 1. Avant / après

| Étape | v1 | v2 |
|---|---|---|
| Déclarer le jeu | `XxxGameSpecSource` + `XxxGameLauncher` (4 méthodes, dont une à 8 paramètres) + `XxxStats` + générateur de variantes | une classe annotée `@GazePlayGame` |
| Enregistrer | nom de fichier contenant `SpecSource` scanné par Gradle | processeur d'annotations → `META-INF/services` |
| Vignette | entrée dans `ThumbnailImage` (cœur) + image dans `gazeplay-core` | `games/<id>/src/main/resources/games/<id>/thumbnail.jpg` |
| Traductions | ligne dans `multilinguism.csv` (cœur) | `games/<id>/src/main/resources/games/<id>/i18n/messages_<lang>.properties` |
| Écran de variantes | `if (nameCode.equals(...))` dans `GameVariantDialog` | généré depuis les métadonnées de l'enum de variantes |
| Nettoyage | `dispose()` manuel (12 vides aujourd'hui) | automatique via `GameScope` |
| Regard + souris | double enregistrement `GazeEvent` / `MouseEvent` | `ctx.gaze().onDwell(node, action)` — la souris est une source de regard |

## 2. Structure d'un module de jeu

```
games/bubbles/
├── build.gradle.kts                       plugins { id("gazeplay.game") }
└── src/
    ├── main/java/net/gazeplay/games/bubbles/
    │   ├── BubblesGame.java               point d'entrée annoté
    │   ├── BubblesVariant.java            enum de variantes (si besoin)
    │   └── logic/…                        logique pure, sans JavaFX, testable
    ├── main/resources/games/bubbles/
    │   ├── thumbnail.jpg                  ≤ 640 px
    │   ├── i18n/messages.properties       anglais (référence)
    │   ├── i18n/messages_fr.properties
    │   ├── images/…  sounds/…
    └── test/java/…                        tests de logique + GameSmokeTest
```

## 3. API (esquisse normative)

```java
@GazePlayGame(
    id = "bubbles",                       // identifiant stable : CLI, stats, profils, chemins
    category = GameCategory.ACTION_REACTION,
    stats = StatsKind.SHOOT,              // remplace les sous-classes de Stats
    variants = BubblesVariant.class,      // optionnel
    music = "sounds/music.mp3"            // optionnel, relatif au dossier du jeu
)
public final class BubblesGame implements Game<BubblesVariant> {

    @Override
    public void start(GameContext ctx, BubblesVariant variant) {
        Image bubble = ctx.assets().image("images/bubble.png");     // cache partagé, redimensionné à l'affichage
        ImageView view = new ImageView(bubble);
        ctx.root().getChildren().add(view);

        ctx.gaze().onDwell(view, () -> {                           // fixation = FIXATION_LENGTH utilisateur
            ctx.audio().play("sounds/pop.mp3");
            ctx.stats().hit();
            ctx.rewards().win(ctx::nextRound);
        });

        ctx.scope().animate(new TranslateTransition(…));          // arrêtée automatiquement à la sortie
        ctx.scope().listen(ctx.size().widthProperty(), (o, a, b) -> relayout());
    }
}
```

### `GameContext`

| Méthode | Rôle |
|---|---|
| `root()` | `Pane` du jeu (vidé et détaché à la sortie) |
| `size()` | dimensions observables de la zone de jeu |
| `gaze()` | `onDwell`, `onEnter`, `onExit`, `track(node, listener)`, `progressIndicator(node)` |
| `assets()` | `image(path)`, `image(path, w, h)`, `media(path)`, `text(path)` — chemins relatifs à `games/<id>/`, cache LRU borné |
| `audio()` | `play(effect)` (pool d'`AudioClip`), `music(path)` |
| `i18n()` | `text(key, args…)` — clés du jeu puis clés communes |
| `stats()` | `hit()`, `miss()`, `score(n)`, `roundCompleted()`, `event(name, data)` |
| `rewards()` | animations de victoire/échec standard |
| `random()` | `RandomGenerator` initialisé par graine (rejouabilité) |
| `settings()` | réglages utilisateur en lecture seule (fixation, vitesse, couleurs, son) |
| `scope()` | `GameScope` : `animate`, `schedule`, `listen`, `media`, `onClose(Runnable)` |
| `nextRound()`, `endGame()` | contrôle de partie |

### Variantes

```java
public enum BubblesVariant implements GameVariant {
    @Variant(label = "variant.color")     COLOR,
    @Variant(label = "variant.portrait")  PORTRAIT;
}
```
Variantes paramétriques (grille, difficulté, nombre) : `record` annoté `@VariantParam(min, max, step)`. L'écran de sélection est généré ; sérialisation stable (`id:VALEUR`) gérée par le SDK.

## 4. Validation à la compilation (`sdk-processor`)

Erreur de compilation si : `id` dupliqué ou non conforme (`[a-z0-9-]+`), vignette absente, clé i18n `game.name`/`game.description` absente en anglais, classe non `public final`, constructeur public sans argument absent.

## 5. Tests fournis (`sdk-testkit`)

```java
@Test void smoke() {
    try (var h = GameHarness.launch(BubblesGame.class, BubblesVariant.COLOR)) {
        h.gaze().fixate(h.find(".bubble"), Duration.ofSeconds(2));
        assertThat(h.stats().hits()).isPositive();
    }   // close() vérifie : scope vide, aucune animation active, jeu collectable par le GC
}
```

## 6. Compatibilité ascendante pendant la migration

`platform/legacy-bridge` implémente l'ancien `IGameContext` au-dessus du nouveau `GameContext` et enveloppe chaque `GameSpecSource` existant en `Game`. Tous les anciens jeux tournent donc dans le nouveau shell dès la v2-alpha ; ils sont ensuite portés un par un (`game-porter`).
