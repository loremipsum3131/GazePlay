# ADR-0014 — Données persistantes des jeux, par profil

- Statut : **Acceptée** (validée explicitement par l'utilisateur le 2026-12-12, y compris l'ajout « images » ci-dessous)
- Date : 2026-12-12

## Contexte

Deux jeux v1 encore sur le pont (retiré depuis, le 2026-12-12) gardent des données d'une partie à l'autre : leurs **trois meilleurs scores**.

| Jeu | Fichier v1 | Format |
|---|---|---|
| biboulejump | `<statistiques du profil>/biboule-jump/highscores.dat` | entiers séparés par `:` (`10:25:31:`) |
| space | `<statistiques du profil>/space-game/highscore.dat` | idem |

`<statistiques du profil>` vaut `~/GazePlay/statistics` pour le profil par défaut et `~/GazePlay/profiles/<nom>/statistics` sinon (`GazePlayDirectories.getUserStatsFolder`).

Le code v1 (`getsetHighscore`) pose plusieurs problèmes :

- Il écrit sur le thread FX, sans écriture atomique, et avec `printStackTrace`.
- Il échoue (`IOException`) tant que le dossier du jeu n'existe pas. Ce dossier n'est créé qu'à la sauvegarde des statistiques de fin de partie : le premier score n'est donc jamais retenu.
- Il range ces scores parmi les statistiques de regard, alors que ce ne sont pas des données de regard.

colors gardait aussi la dernière image choisie (`COLORS_DEFAULT_IMAGE`, copiée dans `<profil>/data/colors`). La v1 range d'ailleurs les données utilisateur de ses jeux dans `GazePlayDirectories.getUserDataFolder` : `~/GazePlay/data` pour le profil par défaut, `~/GazePlay/profiles/<nom>/data` sinon.

Le SDK v2 ne donnait aux jeux aucun moyen de conserver quoi que ce soit, et un jeu ne doit pas écrire de fichier lui-même (CLAUDE.md : chemins confinés, aucune I/O sur le thread FX).

## Décision proposée

1. **API** : `ctx.storage()` (`GameStorage`) stocke de petits textes par clé :
   - `load(clé, résultat)` et `save(clé, texte)` ;
   - clés `[a-z0-9][a-z0-9_-]{0,63}` ;
   - 64 Ki caractères au plus par texte.

   Le jeu choisit son format (par exemple `10:25:31`) et le relit avec prudence.
2. **Emplacement** : `<dossier du profil>/data/<id du jeu>/<clé>.txt`, en UTF-8.
   - C'est la convention v1 `getUserDataFolder` : `~/GazePlay/data/<id>/` pour le profil par défaut, `~/GazePlay/profiles/<nom>/data/<id>/` sinon.
   - Ces données ne sont pas des statistiques de regard : elles ne vont pas dans `statistics/`. L'écran de statistiques ne les exporte pas et ne les supprime pas.
3. **Écriture** :
   - sur un seul thread d'arrière-plan (`gazeplay-game-data`, non démon), dans l'ordre des appels : une lecture demandée après une écriture la voit, y compris d'une partie à la suivante ;
   - atomique (fichier temporaire, puis déplacement) ;
   - à la fermeture de l'application, on attend au plus 10 s les écritures en cours.
4. **Confinement** : comme pour les statistiques, rien sous le dossier du profil ne peut être un lien (`ConfinedPaths.requireNoLinkBelow`). Le dossier du profil, lui, peut être un lien, suivi comme en v1. Les noms (id du jeu, clé) sont vérifiés avant toute I/O.
5. **Tolérance** : un fichier absent, illisible, trop gros (plus de 256 Kio) ou qui n'est pas de l'UTF-8 valide se lit comme « rien ». L'incident est journalisé avec le nom du fichier seulement. Le jeu repart de zéro, et la sauvegarde suivante remplace le fichier.
6. **Reprise des données v1, en lecture seule** : `storage().loadV1Statistics(dossier, fichier)` lit `<profil>/statistics/<dossier>/<fichier>`, avec les mêmes contrôles (noms `[A-Za-z0-9][A-Za-z0-9._-]{0,63}`, pas de lien, taille bornée).
   - Au portage, biboulejump et space lisent le fichier v2, ou à défaut le fichier v1, puis enregistrent en v2.
   - Le fichier v1 n'est jamais modifié : la 1.x peut toujours le lire.
7. **Sans profil** (tests, `GameHarness`) : les textes restent en mémoire pendant la partie. `GameHarness.Options.withProfileDirectory(dossier temporaire)` permet de tester l'écriture réelle. Les tests n'écrivent jamais dans le vrai `~/GazePlay`.

## Ajout du 2026-12-12 : images (colors)

- Statut de l'ajout : **Acceptée** (validée explicitement par l'utilisateur le 2026-12-12 ; ajout compatible, aucun fichier existant n'est modifié).

colors retient la dernière image choisie. Une image ne tient pas dans un petit texte : `GameStorage` reçoit trois méthodes, avec les mêmes règles que les textes (fil `gazeplay-game-data`, ordre des appels, écriture atomique, confinement, fichier inutilisable lu comme « rien ») :

1. `saveImage(clé, image)` : les pixels sont copiés sur le thread FX (simple copie de tableau), puis encodés en PNG et écrits en arrière-plan dans `<profil>/data/<id>/<clé>.png`. 4096 × 4096 pixels au plus ; une image plus grande est refusée (`IllegalArgumentException`).
2. `loadImage(clé, l, h, résultat)` : relit le PNG, décodé en arrière-plan à la taille utile (proportions gardées) ; fichier de plus de 16 Mio, corrompu ou de trop de pixels : « rien ».
3. `loadV1Image(clé de réglage v1, l, h, résultat)` : **reprise en lecture seule** de `COLORS_DEFAULT_IMAGE`. La v1 copiait l'image choisie dans `<profil>/data/colors/` et écrivait son **chemin absolu** dans le `GazePlay.properties` du profil.
   - Le `GazePlay.properties` du profil est lu (1 Mio au plus), jamais écrit.
   - Le chemin n'est accepté que s'il est absolu et, une fois normalisé, **dans `<profil>/data/`** (vu depuis le dossier du profil, ou depuis son dossier réel quand le profil est un lien, comme en v1). Aucun lien sous le dossier du profil, fichier ordinaire PNG/JPEG/GIF/BMP de 16 Mio au plus.
   - La valeur par défaut v1 (`data/colors/images/draw-flower.png`, ressource de la 1.x) et tout autre chemin donnent « rien ». Le chemin n'est jamais journalisé (il nomme l'utilisateur).
   - Au portage, colors lit l'image v2, sinon l'image v1, puis enregistre en v2 à chaque nouveau choix ; la copie v1 et la clé v1 ne sont jamais modifiées (la 1.x continue de les lire).

Ces PNG (`<clé>.png`) côtoient les textes (`<clé>.txt`). Pour colors, ils côtoient aussi les copies v1 de `data/colors/`, qui portent le nom du fichier choisi par l'utilisateur : la clé de colors sera `v2-last-image`, pour qu'une copie v1 ne puisse être remplacée que si l'utilisateur avait choisi un fichier nommé exactement `v2-last-image.png`. Sans profil (tests), les images restent en mémoire pour la partie.

## Conséquences

- C'est un nouveau dossier de données utilisateur (`data/<id>/`). Il ne contient que du texte, sans migration. Il se trouve à côté des copies d'images de colors v1 (`data/colors/*.png`), sans conflit de nom (`<clé>.txt`).
- Les meilleurs scores ne sont pas compris dans l'export RGPD des statistiques. À reconsidérer si l'export doit couvrir tout le profil.
- La règle « un jeu ne touche jamais au système de fichiers » est maintenue : il passe par le SDK.

## Alternatives écartées

- **Écrire dans `statistics/<legacyName>/`** comme la v1 : on y mêlerait des données qui ne sont pas du regard, et la suppression RGPD effacerait les scores.
- **Clés dans `GazePlay.properties`** : `SettingsWriter` n'écrit que les réglages modifiés à l'écran ; y ajouter des données de jeu mélangerait réglages et données, avec un risque sur le fichier le plus sensible (le tracker).
- **API typée (liste d'entiers)** : trop étroite pour colors (image choisie) et les jeux futurs. Le texte suffit.
