# ADR-0016 — BlooBloop, mascotte vectorielle partagée par les jeux

- Statut : **Acceptée** (2026-12-12 : approbation anticipée de l'utilisateur)
- Date : 2026-12-12

## Contexte

GazePlay Rebond adopte une mascotte officielle, **BlooBloop** : un petit monstre rond, deux grands yeux, trois mèches, deux bras, deux pieds. L'utilisateur a fourni un kit (`docs/refonte/mascotte/` : spécification `SPEC-BLOOBLOOP.md`, `manifest.json`, catalogue des SVG, planche artistique) : 15 expressions en SVG 256 × 256, calques nommés (`feet`, `arms`, `body`, `eyes`, `pupils`, `brows`, `mouth`), peintures sémantiques (`data-fill-role`, `data-stroke-role` : `body`, `outline`, `eyeWhite`, `pupil`, `mouth`, `tongue`, `highlight`), 8 couleurs de corps, Mangue `#FFB800` par défaut.

Contraintes : les jeux ne dépendent que de `platform/sdk` ; aucune nouvelle dépendance ; JavaFX `SVGPath` ne lit que des données de tracé, pas un document SVG ; public d'enfants polyhandicapés (mouvements doux, aucun clignotement, mouvement réduit, contraste, jamais d'émotion négative en sanction) ; aucun changement de la chaîne du regard.

## Décision

1. **Moteur dans le SDK** : paquet `net.gazeplay.sdk.mascot` (`platform/sdk`), JavaFX pur, sans dépendance. Les 15 SVG d'émotion du kit sont des ressources du SDK (`net/gazeplay/sdk/mascot/emotions/`, 36 Ko) ; les pièces (`svg/parts`) ne sont pas copiées : les fichiers d'émotion les contiennent toutes.
2. **Lecteur SVG restreint** (`MascotSvg`) : analyseur DOM du JDK configuré de façon sûre (`FEATURE_SECURE_PROCESSING`, `disallow-doctype-decl`, aucune entité ni accès externe, XInclude désactivé), fichier de 256 Kio au plus. Sous-ensemble accepté : `svg` (avec `viewBox`) > `g id` > `path`/`ellipse`/`circle` ; attributs de géométrie, `fill`, `stroke`, `stroke-width`, `stroke-linecap`, `stroke-linejoin`, `id`, rôles ; couleurs hexadécimales ou nommées ; tracés en commandes absolues `M Q C L Z` avec leur nombre exact de coordonnées. Tout le reste (élément, attribut comme `transform` ou `style`, commande `A`/`H`/relative, texte, DTD) est **refusé** par une `MascotFormatException` qui nomme le fichier et la cause. Les 15 fichiers sont lus une fois par exécution (`MascotLibrary`, immuable ensuite) ; chaque `MascotView` construit ses propres nœuds natifs (`SVGPath`, `Ellipse`, `Circle`).
3. **Trois axes indépendants** dans `MascotView` (un `Region`) :
   - **émotion** (`Emotion`, 15 valeurs) : remplace les calques du visage (yeux, pupilles, sourcils, bouche) et la pose des bras par défaut, en fondu de 300 ms (immédiat en mouvement réduit) ; corps et pieds sont communs ;
   - **animation** (`MascotAnimation` : `IDLE`, `BLINK`, `CELEBRATE`, `WINK`, `WAVE`, `SQUASH_STRETCH`, `PEEK`, `POINT`) : transformations de groupes persistants (corps entier, chaque bras, chaque œil), une `Timeline` réutilisée par groupe ; une animation interrompue remet son groupe au repos ; changer d'émotion ou de couleur ne l'arrête pas ;
   - **personnalisation** (`MascotPalette`, `MascotPreset`) : peintures liées aux rôles ; seule la couleur du corps se choisit. Contour sombre du kit, ou clair quand il n'atteint pas 3:1 sur le corps ; si le corps se confond avec le fond connu (`backdrop`), le contour qui ressort le plus du fond (`MascotContrast`, luminance WCAG 2.x). Contraste élevé : contour × 1,6. Halo statique optionnel : silhouette floutée au repos, rendue une fois et mise en cache (un effet sur la figure animée serait recalculé à chaque image).
4. **Regard** : `lookAt` (coordonnées de scène), `lookAtScreen`, `lookAtCentre` ; pupilles bornées à l'intérieur du blanc de l'œil, contour épais compris (géométrie vérifiée par échantillonnage), absentes yeux fermés, cœurs de LOVE fixes. Décorative par défaut (`mouseTransparent`, jamais cible, jamais de focus). `bindGaze(ctx.gaze(), DwellSpec, action)` la rend interactive par le moteur existant : une inscription de survol (les yeux suivent) et une de fixation (activation), sur une zone carrée fixe que les animations ne déplacent jamais. Aucun second moteur de regard ; aucune émotion déduite d'une absence de regard.
5. **Jeux** : `MascotView.forGame(ctx, taille)` applique les préférences du profil et libère la mascotte avec le `GameScope`. Rôle `MascotRole.COMPANION` (défaut : cachée et jamais cible si `MASCOT_ENABLED=false`) ou `MascotRole.GAME_TARGET` (`forGame(ctx, taille, MascotRole.GAME_TARGET)` : BlooBloop est le gameplay, affiché quel que soit `MASCOT_ENABLED`). Réserves du gardien levées (2026-12-12) : le découpage de PEEK ne rogne pas la zone de regard, seule la zone reçoit la souris, fermer l'inscription de `bindGaze` rend la mascotte décorative, ne pas redimensionner pendant une fixation ; les SVG sont lus au démarrage sur le fil du lanceur (`GazePlayApplication.init`). Aucun jeu n'est modifié par cette décision ; l'intégration pilote dans un jeu viendra après validation du Studio.
6. **BlooBloop Studio** (`v2/app`, `MascotStudio`) : écran de l'aidant ouvert depuis les réglages (bouton au clic, confirmation en `GAZE_DRIVEN_CURSOR`), commandes par tuiles à fixation, suivi du regard en lecture seule (`FxGazeService.record`), mesures de rendu affichées.

### Préférences par profil

Clés **v2 uniquement** du `GazePlay.properties` du profil, ignorées et conservées par GazePlay 1.x (même mécanisme que `GAZE_DRIVEN_CURSOR`, `HIDDEN_GAMES`). Lues par `LegacySettingsReader` → `MascotSettings.read` → `Settings.mascot()` (`MascotPreferences`, visible des jeux par `ctx.settings().mascot()`) ; écrites par le Studio via `SettingsService` / `SettingsWriter` (écriture atomique, `.bak` avant la première écriture, autres clés conservées).

| Clé | Valeurs | Défaut | Valeur invalide |
|---|---|---|---|
| `MASCOT_ENABLED` | `true` / `false` | `true` | défaut |
| `MASCOT_COLOR` | `#RRGGBB` (couleur du corps) | `#FFB800` | défaut |
| `MASCOT_SIZE` | % de la taille choisie par le jeu, 50 à 200 | `100` | hors bornes : ramenée aux bornes ; non numérique : défaut |
| `MASCOT_HALO` | `true` / `false` | `false` | défaut |
| `MASCOT_HIGH_CONTRAST` | `true` / `false` | `false` | défaut |
| `MASCOT_REDUCED_MOTION` | `true` / `false` | `false` | défaut |
| `MASCOT_GREETING` | `true` / `false` : BlooBloop salue l'enfant au début des jeux qui l'affichent | `false` (aucun son non choisi) | défaut |
| `MASCOT_GREETING_NAME` | prénom salué, 40 caractères au plus, sans caractère de contrôle ; vide : `USER_NAME` du profil, sinon « Bonjour ! » | vide | vide |

### Salutation (ajout du 2026-12-12, validé par l'utilisateur)

`MascotView.say(texte, audio, fini)` : bulle de parole (texte quasi noir sur blanc chaud, contraste ≈ 17:1, 24 px à la taille par défaut, au-dessus de BlooBloop s'il y a la place, sinon à côté, jamais sur le visage ; transparente à la souris, jamais cible) et **babil MIDI** : une note par syllabe (`MascotSpeech` : groupes de voyelles fr/en, `e` muet final), boîte à musique (programme GM 10), pentatonique de do5, montée puis descente par degrés, ≈ 7 syllabes/s, bouche qui s'ouvre en rythme sans changer d'émotion ; bulle retirée 1,8 s après la dernière syllabe, puis `fini`. Pas de synthèse vocale ni de voix enregistrée. Mouvement réduit : bulle et notes, bouche immobile ; volume des effets 0 : bulle seule ; une autre parole, une nouvelle émotion, `stopSpeaking()` ou `dispose()` l'interrompent proprement. `MascotView.greet(ctx, fini)` : « Bonjour Alex ! » (`mascot.greeting`, `mascot.greeting.noName`) si `MASCOT_GREETING`. Le prénom est une donnée personnelle : dans le fichier du profil seulement, jamais journalisé. Le Studio (onglet « Salutation ») joue les notes avec le synthétiseur MIDI des jeux (`MidiAudio`, libéré à sa fermeture).

## Conséquences

- Le composant `Settings` du SDK gagne un 15ᵉ composant (`mascot`) ; le constructeur à 14 arguments est conservé (préférences par défaut) : aucun jeu ni test existant ne change.
- `MascotLibrary` lit 15 petits fichiers du class path à la première mascotte (quelques millisecondes) ; `MascotLibrary.preload()` permet de le faire hors du thread FX.
- Coût de rendu mesuré par `MascotPerformanceTest` (`build/reports/mascot-performance.txt`). Sur écran virtuel Xephyr en rendu logiciel (`prism.order=sw`), **ordre de grandeur seulement** : 1 mascotte animée ≈ 60 images/s, 5 ≈ 50, 20 ≈ 40, 20 avec halo ≈ 24 (avant la mise en cache du halo : ≈ 6). Les mesures réelles se font sur le matériel cible (compteur du Studio).
- Le gardien eye-tracker doit confirmer que `bindGaze` et le Studio n'utilisent que les inscriptions et l'enregistrement existants (aucun changement de `FxGazeService`).
- À valider avec les enfants et les accompagnants avant toute généralisation (spécification du kit) : lisibilité des expressions, tailles, fonds, mouvement réduit, matériel cible.
