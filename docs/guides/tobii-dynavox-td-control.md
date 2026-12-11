# GazePlay avec un appareil Tobii Dynavox et TD Control (TD I-13…)

> Windows Eye Control n'est pas couvert : par défaut, son pointeur ne suit pas le regard en continu. À valider avant de le recommander.

> **Statut : non validé sur matériel.** Ce guide décrit la configuration prévue. Les noms des réglages de TD Control sont donnés à titre indicatif : ils varient selon les versions. Faites remonter les écarts constatés.

## Principe

Sur un TD I-13, **TD Control** pilote Windows au regard : il déplace le pointeur de la souris là où l'utilisateur regarde, et il peut aussi cliquer après une fixation.

GazePlay traite ce pointeur comme un regard : en mode souris, ses jauges de fixation se remplissent sous le pointeur, comme avec un eye-tracker.

## Deux façons de jouer

| | Mode souris + TD Control (recommandé) | Mode Tobii direct |
|---|---|---|
| Réglage GazePlay | `EYE_TRACKER=mouse_control` et `GAZE_DRIVEN_CURSOR=true` (ou `keyboard`) | `EYE_TRACKER=tobii` |
| TD Control | actif, le pointeur suit le regard en continu | **mis en pause par l'aidant** pendant le jeu |
| Avantage | rien d'autre à installer, même usage que pour Windows | regard lu directement, sans passer par le pointeur |
| À vérifier | que le pointeur suit le regard en continu | **expérimental** : rien ne garantit que le tracker intégré réponde au pilote Tobii Stream Engine utilisé par GazePlay (version, licence). En cas d'échec, GazePlay affiche « eye-tracker non disponible » et reste utilisable au pointeur. |

> **Attention : mettre TD Control en pause enlève à l'utilisateur le contrôle de Windows et de sa communication (CAA).** Seul l'aidant doit le faire, puis le réactiver après le jeu (ou utiliser la reprise au regard de TD Control si la version installée la propose).

## Réglages de TD Control (mode souris)

1. **Le pointeur doit suivre le regard en continu.** C'est le mode souris de TD Control. Les modes où le pointeur ne bouge qu'au moment d'un clic ne conviennent pas : les jauges de GazePlay ne se rempliraient pas.
2. **Clic par fixation de TD Control** : il peut rester actif, GazePlay en tient compte avec `GAZE_DRIVEN_CURSOR` :
   - **dans les menus**, les tuiles ignorent les clics : seule la fixation de GazePlay sélectionne. Elle n'agit qu'après que le regard a quitté puis retrouvé la tuile, si bien qu'un écran qui apparaît sous un regard immobile ne s'enchaîne jamais tout seul. Sans cette option, un clic de TD Control arrivant juste après la sélection de GazePlay pourrait choisir une tuile de l'écran suivant ;
   - **en jeu**, avec `GAZE_DRIVEN_CURSOR=true`, le bouton **Menu** ne quitte pas directement la partie. Il affiche « Quitter le jeu ? Appuie ici pour confirmer » en bas de l'écran, valable 3 s. Cette confirmation ne compte que si le pointeur est venu dessus après son apparition. Un regard qui reste dans le coin du bouton ne fait donc jamais quitter la partie ;
   - pour un utilisateur qui ne lit pas, et qui pourrait regarder la confirmation par curiosité, `GAZE_DRIVEN_CURSOR=keyboard` supprime le bouton **Menu** en jeu : seul l'aidant quitte, avec la touche **Q**.
3. **Lissage et vitesse du pointeur** : les réglages par défaut conviennent. Une tuile qui apparaît sous un pointeur immobile ne se remplit pas : il faut que le regard en sorte puis y revienne.

## Réglages de GazePlay

Dans `GazePlay/GazePlay.properties`, dans le dossier de l'utilisateur :

```properties
EYE_TRACKER=mouse_control
GAZE_DRIVEN_CURSOR=true
```

Valeurs de `GAZE_DRIVEN_CURSOR` :
- `false` : valeur par défaut ;
- `true` : le bouton Menu demande une confirmation ;
- `keyboard` : pas de bouton Menu en jeu, seulement la touche Q.

Cette clé est propre à GazePlay 2 ; GazePlay 1.x l'ignore. Elle existe aussi en option de ligne de commande : `--gaze-cursor` ou `--gaze-cursor=keyboard`.

La touche **Q** (`QUIT_KEY`) quitte toujours un jeu directement, pour l'aidant.

> **Jeux GazePlay 1.x** lancés depuis le menu (jeux pas encore portés) : ils ne sont **pas protégés**. Leur bouton d'accueil quitte la partie dès un clic, y compris un clic par fixation de TD Control, comme dans GazePlay 1.x.

## Vérifications sur l'appareil

- [ ] Le menu s'ouvre, et une tuile regardée se remplit puis lance le jeu.
- [ ] Au retour au menu, avec le regard immobile sur une tuile, rien ne se lance tout seul.
- [ ] Un jeu à fixation (Gobelets, Tape-taupe) : la jauge se remplit sous le regard, au bon rythme.
- [ ] Un jeu sans fixation (Tir, Diviseur) : les cibles réagissent dès que le regard les touche.
- [ ] Regarder longuement le bouton **Menu** en jeu, avec le clic de TD Control actif : la partie continue, et seule la confirmation apparaît en bas.
- [ ] Valider la confirmation : retour au menu.
- [ ] Mode Tobii direct, avec TD Control en pause : le regard est-il reconnu ? (avertissement « eye-tracker non disponible » sinon)
- [ ] Avec `FIXATION_LENGTH` à 500, 1000 et 2000 ms, et le clic par fixation de TD Control actif : menu, variantes, jeu, puis fin de manche, menu. Aucun écran ne s'enchaîne tout seul.
- [ ] Le pointeur reste-t-il « continu » avec un lissage fort ? Les jauges se remplissent-elles ?
- [ ] Un jeu GazePlay 1.x lancé depuis le menu : il fonctionne comme en 1.x (et son bouton d'accueil n'est pas protégé).
- [ ] Après qu'un jeu 1.x a modifié un réglage, `GAZE_DRIVEN_CURSOR` est toujours présent dans `GazePlay.properties`.
