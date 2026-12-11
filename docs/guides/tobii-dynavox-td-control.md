# GazePlay avec un appareil Tobii Dynavox et TD Control (TD I-13…)

> **Statut : non validé sur matériel.** Ce guide décrit la configuration prévue. Les noms des réglages de TD Control sont donnés à titre indicatif : ils varient selon les versions. Faites remonter les écarts constatés.

## Principe

Sur un TD I-13, **TD Control** pilote Windows au regard : il déplace le pointeur de la souris là où l'utilisateur regarde, et il peut aussi cliquer après une fixation.

GazePlay traite ce pointeur comme un regard : en mode souris, ses jauges de fixation se remplissent sous le pointeur, comme avec un eye-tracker.

## Deux façons de jouer

| | Mode souris + TD Control (recommandé) | Mode Tobii direct |
|---|---|---|
| Réglage GazePlay | `EYE_TRACKER=mouse_control` et `GAZE_DRIVEN_CURSOR=true` | `EYE_TRACKER=tobii` |
| TD Control | actif, le pointeur suit le regard en continu | **en pause** pendant le jeu |
| Avantage | rien d'autre à installer, même usage que pour Windows | regard lu directement, sans passer par le pointeur |
| À vérifier | que le pointeur suit le regard en continu | que le tracker de l'appareil répond au pilote Tobii Stream Engine |

## Réglages de TD Control (mode souris)

1. **Le pointeur doit suivre le regard en continu.** C'est le mode souris de TD Control. Les modes où le pointeur ne bouge qu'au moment d'un clic ne conviennent pas : les jauges de GazePlay ne se rempliraient pas.
2. **Clic par fixation** : le plus simple est de le mettre en pause pendant le jeu. GazePlay valide déjà tout par fixation. S'il reste actif :
   - **dans les menus**, il n'y a pas de conflit : le clic et la fixation de GazePlay mènent à la même action ;
   - **en jeu**, le bouton **Menu** ne quitte pas directement la partie. Il affiche « Quitter le jeu ? Appuie ici pour confirmer » en bas de l'écran, à valider dans les 3 s. Un regard qui reste dans le coin du bouton ne fait donc jamais quitter la partie.
3. **Lissage et vitesse du pointeur** : les réglages par défaut conviennent. Un pointeur qui saute d'un point à l'autre fonctionne aussi : une tuile qui apparaît sous un pointeur immobile ne se déclenche pas toute seule.

## Réglages de GazePlay

Dans `GazePlay/GazePlay.properties`, dans le dossier de l'utilisateur :

```properties
EYE_TRACKER=mouse_control
GAZE_DRIVEN_CURSOR=true
```

`GAZE_DRIVEN_CURSOR` est propre à GazePlay 2 ; GazePlay 1.x l'ignore. On peut aussi lancer GazePlay avec l'option `--gaze-cursor`.

La touche **Q** (`QUIT_KEY`) quitte toujours un jeu directement, pour l'aidant.

## Vérifications sur l'appareil

- [ ] Le menu s'ouvre, et une tuile regardée se remplit puis lance le jeu.
- [ ] Au retour au menu, avec le regard immobile sur une tuile, rien ne se lance tout seul.
- [ ] Un jeu à fixation (Gobelets, Tape-taupe) : la jauge se remplit sous le regard, au bon rythme.
- [ ] Un jeu sans fixation (Tir, Diviseur) : les cibles réagissent dès que le regard les touche.
- [ ] Regarder longuement le bouton **Menu** en jeu, avec le clic de TD Control actif : la partie continue, et seule la confirmation apparaît en bas.
- [ ] Valider la confirmation : retour au menu.
- [ ] Mode Tobii direct, avec TD Control en pause : le regard est-il reconnu ? (avertissement « eye-tracker non disponible » sinon)
- [ ] Un jeu GazePlay 1.x lancé depuis le menu : il fonctionne comme en 1.x.
