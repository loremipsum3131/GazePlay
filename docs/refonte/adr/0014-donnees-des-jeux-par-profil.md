# ADR-0014 — Données persistantes des jeux, par profil

- Statut : **Acceptée** (2026-12-12 : l'utilisateur a accepté à l'avance les recommandations, dont cette ADR telle quelle)
- Date : 2026-12-12

## Contexte

Deux jeux v1 encore sur le pont gardent des données d'une partie à l'autre : leurs **trois meilleurs scores**.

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

## Conséquences

- C'est un nouveau dossier de données utilisateur (`data/<id>/`). Il ne contient que du texte, sans migration. Il se trouve à côté des copies d'images de colors v1 (`data/colors/*.png`), sans conflit de nom (`<clé>.txt`).
- Les meilleurs scores ne sont pas compris dans l'export RGPD des statistiques. À reconsidérer si l'export doit couvrir tout le profil.
- La règle « un jeu ne touche jamais au système de fichiers » est maintenue : il passe par le SDK.

## Alternatives écartées

- **Écrire dans `statistics/<legacyName>/`** comme la v1 : on y mêlerait des données qui ne sont pas du regard, et la suppression RGPD effacerait les scores.
- **Clés dans `GazePlay.properties`** : `SettingsWriter` n'écrit que les réglages modifiés à l'écran ; y ajouter des données de jeu mélangerait réglages et données, avec un risque sur le fichier le plus sensible (le tracker).
- **API typée (liste d'entiers)** : trop étroite pour colors (image choisie) et les jeux futurs. Le texte suffit.
