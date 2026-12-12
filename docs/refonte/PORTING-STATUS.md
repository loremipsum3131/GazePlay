# État du portage des jeux

> Généré initialement le 2026-12-11 depuis `gazeplay-games`. Mettre à jour la colonne **Statut** à chaque portage (`legacy` → `bridge` → `porté` → `optimisé`).
> Colonne « Assets » : estimation à partir des chemins `"data/<dossier>/"` cités dans le code (0,0 = chemins construits dynamiquement, à vérifier).
> Jeu de référence pour le portage : **bubbles** (à porter en premier), puis **creampie**.

| Package | Jeux exposés (nameCode) | Fichiers | Lignes | Assets (Mo) | dispose vide | Statut |
|---|---|---:|---:|---:|---|---|
| `TowerDefense` | TowerDefense | 21 | 1794 | 0.5 |  | legacy |
| `biboulejump` | BibJump | 8 | 708 | 0.0 |  | legacy |
| `blocs` | Blocks | 4 | 350 | 0.0 | vide | **porté** (`v2/games/blocs` : Blocks → `blocs`, variantes 2×2 à 9×9) ; une classe commune avec ScratchCard comme en v1 ; écarts : limiteur v1 non porté ; vignette 143 → 15 Ko |
| `bottle` | Bottle | 5 | 473 | 1.9 | vide | **porté** (`v2/games/bottle`, 24 variantes en 6 groupes comme les onglets v1 : Tiny, Small, Normal, High, Big, Infinity) ; règles v1 conservées (une balle à la fois, retour d'une bouteille « Infinity » après 2,5 s qui autorise un nouveau lancer) ; écarts : bouton « recommencer », voile et score final v1 jamais affichés (toujours désactivés et transparents) non repris, limiteur v1 non porté ; ressources 2,25 Mo → 298 Ko (images redimensionnées à leur taille d'affichage maximale et PNG en palette, fond 1920 px, son WAV 161 → MP3 26 Ko, vignette 282 → 20 Ko) |
| `bubbles` | ColoredBubbles, PortraitBubbles | 10 | 634 | 0.9 |  | **porté** (`v2/games/bubbles` : ColoredBubbles → id `bubbles`, PortraitBubbles → id `bubbles-portrait`, ressources partagées) ; écarts connus : limiteur de partie v1 (score/temps) non porté — la notion manque au SDK ; bulles portraits : les éclats montrent la photo éclatée (v1 : dix autres photos décodées par bulle) |
| `cakes` | Cakes | 7 | 883 | 0.8 |  | legacy |
| `cassebrique` | CasseBrique | 6 | 502 | 0.0 |  | legacy |
| `colorblend` | colorblend | 4 | 395 | 0.9 | vide | **porté** (`v2/games/colorblend`) ; écart notable : le jeu réagit maintenant aussi à l'eye-tracker (en v1 il n'était inscrit qu'au canal souris, le tracker n'y faisait rien) ; clic immédiat v1 non porté (fixation seulement) ; ressources 1,58 Mo → 78 Ko |
| `colors` | Coloring | 8 | 1743 | 12.4 | vide | legacy |
| `connect4` | Connect4 | 6 | 463 | 0.1 |  | **porté** (`v2/games/connect4`, le joueur ou l'ordinateur commence) ; règles v1 conservées, y compris : après une victoire le joueur commence toujours, il peut encore jouer pendant la transition s'il a gagné, et une grille pleine sans gagnant bloque la partie (la v1 levait une exception, la v2 ne fait rien) ; écarts : jetons recolorés au lieu d'être recréés (42 cercles par coup en v1), limiteur v1 non porté ; ressources 118 → 61 Ko (son WAV 68 → MP3 13 Ko, vignette 51 → 48 Ko) |
| `creampie` | Creampie | 6 | 423 | 0.5 |  | **porté** (`v2/games/creampie`, id `creampie`) ; écarts connus : limiteur v1 non porté, priorité d'affichage v1 (`absolutePriority`) non reprise, zones d'intérêt (AOI) des stats en phase 5 |
| `cups` | CupsBalls | 10 | 795 | 0.0 |  | **porté** (`v2/games/cups`, 3 ou 5 gobelets) ; écarts : gobelets sélectionnables seulement après le mélange et la pause de 2 s (intention v1 ; la v1 effective acceptait le regard dès le dernier mouvement — **à arbitrer**), limiteur et zones d'intérêt (AOI) v1 non portés, catégorie unique (MEMORIZATION) ; ressources 51 → 18 Ko |
| `dice` | Dice | 4 | 292 | 0.1 | vide | **porté** (`v2/games/dice`, 1 à 6 dés) ; écarts : catégorie unique (SELECTION, la v1 en avait 3), sons des dés simultanés ; **rendu 3D à vérifier à l'écran** (Xephyr n'a pas de 3D) ; ressources 278 → 38 Ko |
| `divisor` | Divisor, Rabbits | 7 | 498 | 1.0 |  | **porté** (`v2/games/divisor` : Divisor → `divisor`, Rabbits → `divisor-rabbits`) ; écarts : limiteur v1 non porté, vitesse lue au lancement ; ressources 1,33 Mo → 257 Ko |
| `dottodot` | DotToDot | 7 | 502 | 0.0 |  | legacy |
| `draw` | Scribble | 8 | 371 | 0.0 | vide | legacy |
| `egg` | EggGame, PersonalizeEggGame | 8 | 475 | 1.1 |  | **porté** (`v2/games/egg` : EggGame → `egg`, PersonalizeEggGame → `egg-personalize`, 8 variantes) ; écarts : couleur de jauge `PROGRESS_BAR_COLOR` non lue (jaune v1 par défaut), limiteur v1 non porté ; onglets v1 Classic / ImageShrink (groupes de variantes du SDK) ; ressources 1,30 → 0,97 Mo (sons non réencodés) |
| `flowerOfNumbers` | FlowerOfNumbers | 5 | 750 | 0.5 |  | **porté** (`v2/games/flowerofnumbers`) ; bug v1 corrigé : un tour pouvait compter deux buts (copies en vol, fixation < 700 ms) ; texte rendu par JavaFX au lieu d'AWT (glyphes possiblement un peu différents) ; ressources 568 → 257 Ko |
| `follow` | Follow | 7 | 685 | 0.1 |  | legacy |
| `gazeRace` | GazeRace | 8 | 1015 | 0.1 |  | legacy |
| `gazeplayEval` | GazePlayEval | 9 | 1407 | 4.2 |  | legacy |
| `gazeplayEvalTest` | GazePlayEvalTest | 9 | 1269 | 4.4 |  | legacy |
| `goosegame` | GooseGame | 13 | 934 | 1.3 |  | legacy |
| `horses` | Horses, Horses Simplified | 13 | 867 | 0.8 |  | legacy |
| `labyrinth` | Labyrinth | 16 | 1770 | 4.4 | vide | legacy |
| `ladder` | Ladder | 5 | 435 | 0.0 |  | **porté** (`v2/games/ladder`, sans variante) ; aucun écart de règle (durée d'un segment = `ANIMATION_SPEED_RATIO` / 2 s, bizarrerie v1 conservée : plus rapide = plus lent) ; limiteur v1 non porté ; ressources 93 → 27 Ko (personnage 44 → 10 Ko en palette, vignette 49 → 18 Ko) |
| `literacy` | Letters | 6 | 635 | 1.2 |  | **porté** (`v2/games/literacy`, 2x2 à 3x3, voix française ou anglaise) ; `QUESTION_LENGTH` de l'utilisateur, catégories v1 (sélection, mémorisation, lecture) ; vignette 376 → 24 Ko, sons inchangés (1,26 Mo, déjà compressés) |
| `magiccards` | MagicCards | 6 | 543 | 4.7 |  | **porté** (`v2/games/magiccards`, grilles 2x2 à 3x3, images de `images/magiccards` ou par défaut) ; écarts : couleur de jauge non lue, score affiché et limiteur v1 non portés ; ressources 483 → 144 Ko |
| `magicpotions` | Potions | 8 | 702 | 6.9 |  | **porté** (`v2/games/magicpotions`) ; incohérence v1 conservée : pendant un versement, la souris est bloquée mais pas le tracker ; limiteur v1 non porté ; ressources 3,25 → 0,50 Mo |
| `math101` | Math101: Addition, Math101: All operations, Math101: Division, Math101: Multiplication, Math101: Substraction | 18 | 1035 | 5.8 |  | legacy |
| `memory` | Memory, MemoryLetters, MemoryNumbers, OpenMemory, OpenMemoryLetters, OpenMemoryNumbers | 15 | 1095 | 0.5 |  | **porté** (`v2/games/memory` : 6 jeux, une classe commune comme en v1, 6 variantes) ; écarts : niveau dynamique de Memory chiffres plafonné à 10 (la v1 levait une exception au niveau 11), limiteur v1 non porté, catégorie unique ; ressources 2,80 → 0,82 Mo ; (bug corrigé à la relecture : une 3ᵉ carte pouvait se retourner quand souris et tracker agissaient ensemble) |
| `moles` | WhacAMole | 7 | 685 | 0.3 |  | **porté** (`v2/games/moles`, variantes BIBOULE et USERP) ; écarts : limiteur et zones d'intérêt (AOI) v1 non portés, couleur de jauge non lue, jauge « fantôme » v1 (taupe tapée à sa sortie suivante sans regard) supprimée ; ressources 306 → 163 Ko (WAV non convertis) |
| `ninja` | Ninja | 7 | 604 | 0.1 |  | **porté** (`v2/games/ninja`, 10 variantes) ; écarts : bug v1 de `DYNAMIC_HORIZONTAL` corrigé (la cible sortait sous l'écran dans ~40 % des cas en 1920×1080 : ordonnée lue sur `layoutX`), limiteur v1 non porté, jauge sans les réglages de couleur/taille ; son 157 → 12 Ko, vignette 133 → 21 Ko |
| `opinions` | Opinions | 6 | 330 | 5.2 | vide | **porté** (`v2/games/opinions`, 5 variantes) ; bug v1 conservé (la manche compte les tirages d'image, pas les réponses) ; 4,4 Mo d'images v1 jamais utilisées non copiées ; ressources 5,3 Mo → 245 Ko |
| `order` | Order | 6 | 378 | 0.0 |  | **porté** (`v2/games/order`, 3, 5 ou 7 cibles) ; écarts : limiteur v1 non porté, garde-fou de 10 000 tirages au placement (la v1 bouclait sans fin sur un écran trop petit) ; ressources 74 → 42 Ko (images 28 → 12 Ko sans perte, vignette 46 → 29 Ko) |
| `pet` | Pet | 5 | 1146 | 2.3 |  | legacy |
| `pianosight` | Piano | 9 | 913 | 0.5 | vide | legacy |
| `race` | FrogsRace | 6 | 812 | 1.3 |  | legacy |
| `rockPaperScissors` | RockPaperScissors | 7 | 526 | 0.7 | vide | **porté** (`v2/games/rockpaperscissors`, 7 variantes) ; bug v1 corrigé : pendant le résultat, le signe choisi n'était bloqué que pour la souris (le tracker pouvait le rechoisir et compter la manche deux fois) ; onglets v1 caché / visible, nom du joueur pris dans le profil (`USER_NAME`, « Joueur » sans nom) ; ressources 833 → 104 Ko |
| `room` | Room | 6 | 330 | 1.1 | vide | legacy |
| `rushhour` | RushHour | 6 | 2874 | 0.0 |  | **porté** (`v2/games/rushhour`, 33 niveaux en données générées par `scripts/games/rushhour/gen_levels.py`, chacun vérifié soluble) ; bug v1 corrigé : coordonnées locales lues comme écran (en 4:3 et 5:4 le taxi ne pouvait pas sortir, jeu impossible à gagner) ; regard perdu > 300 ms : la voiture est relâchée (v1 : figée), à valider sur matériel ; 33 niveaux en onglets v1 (1-5, 6-11… 30-33) ; ressources 159 → 32 Ko |
| `scratchcard` | ScratchCard | 3 | 83 | 0.0 |  | **porté** (dans `v2/games/blocs`, id `blocs-scratchcard`, même code que Blocks comme en v1) ; écarts : limiteur v1 non porté ; vignette 139 → 23 Ko |
| `shooter` | ShootTheBiboules, ShootTheRobots | 8 | 811 | 1.6 |  | **porté** (`v2/games/shooter` : ShootTheBiboules → `shooter`, ShootTheRobots → `shooter-robots`) ; écarts : limiteur v1 non porté, musique de fond v1 non portée (manque au SDK), main qui suit le regard sur le fond (bug v1 corrigé : elle suivait les coordonnées locales d'une cible) ; ressources 1,66 Mo → 689 Ko |
| `simon` | Simon | 8 | 702 | 1.3 |  | legacy |
| `slidingpuzzle` | Puzzle | 6 | 685 | 0.0 |  | legacy |
| `soundsoflife` | SoundsOfLife | 7 | 344 | 48.0 |  | legacy |
| `space` | SpaceGame | 8 | 1125 | 1.1 | vide | legacy |
| `spotthedifferences` | SpotDifference | 5 | 345 | 3.3 |  | **porté** (`v2/games/spotthedifferences`, 7 puzzles) ; écarts : « Rejouer » repart du premier puzzle (la v1 enchaînait le suivant ; le SDK n'a pas d'état conservé entre manches), zones d'intérêt (AOI) et limiteur v1 non portés, catégorie unique ; ressources 3,46 → 1,21 Mo |
| `sprintFinish` | SprintFinish, SprintFinishMouse | 10 | 2022 | 1.0 |  | **porté** (`v2/games/sprintfinish` : SprintFinish → `sprintfinish`, SprintFinishMouse → `sprintfinish-mouse`, 17 niveaux) ; clavier branché sur la scène (le SDK n'a pas encore d'API clavier, filtres retirés à la fin du jeu) ; dans la version pointeur, le chat suit le regard partout (v1 : seulement sur les cibles, bug) ; ressources 1,03 Mo → 185 Ko |
| `surviveAgainstRobots` | SurviveAgainstRobots, SurviveAgainstRobotsMouse | 16 | 1817 | 0.5 |  | legacy |
| `ticTacToe` | TicTacToe | 6 | 675 | 0.0 |  | **porté** (`v2/games/tictactoe`, 2 joueurs ou contre l'ordinateur) ; règles v1 conservées (l'ordinateur prend la case en haut à gauche si elle est libre, une ligne de l'ordinateur ou une grille pleine vide la grille 2 s plus tard, souris ignorée 2 s au lancement) ; écart : quand le joueur remplit la dernière case contre l'ordinateur, la v1 se figeait (boucle infinie de l'ordinateur sur une grille pleine) ; la v2 vide la grille et l'ordinateur commence la suivante, comme la v1 le prévoyait ; limiteur v1 non porté ; ressources 46 → 32 Ko (vignette 43 → 29 Ko, images inchangées) |
| `trainSwitches` | TrainSwitches | 10 | 1243 | 3.1 |  | legacy |
| `whereisit` | FindTheOddOneOut, WhereIsIt, WhereIsTheAnimal, WhereIsTheColor, WhereIsTheFlag, WhereIsTheLetter, WhereIsTheNumber, WhereIsTheShape, WhereIsTheSound | 33 | 2155 | 4.2 |  | **8 jeux portés sur 9** (`v2/games/whereisit` : animal, couleur, drapeau, lettre, nombre, forme, son, intrus) ; **WhereIsIt personnalisé reste sur le pont 1.x** (le SDK ne lit pas `WHERE_IS_IT_DIR` ni ses sous-dossiers, `questions.csv` et sons) ; plantages v1 corrigés (CSV des formes, test du chi² au-delà de 32 bonnes réponses, « greater flamingo », image WebP) ; `QUESTION_LENGTH` et `QUESTION_REASKED_ON_FAIL` de l'utilisateur, onglets v1 des variantes ; ressources 189,7 → 94,3 Mo ; (« Où est le son ? » joue maintenant ses sons dans toutes les langues ; la v1 n'en jouait aucun hors fr/en/zh) |

Total : 53 packages, 452 fichiers, 45048 lignes.
