# ADR-0011 — Format et stockage des statistiques v2

- Statut : **Acceptée** (validée par l'utilisateur le 2026-12-11)
- Date : 2026-12-11

## Contexte

À chaque fin de partie, la v1 (`Stats.saveStats`) écrit dans `<profil>/statistics/<nom de stats du jeu>/<date>/` :

- **`<horodatage>-replayData.json`** : graine, jeu, variante, buts atteints et à atteindre, erreurs, cycle de vie, durées entre buts, séquence de fixations, et toutes les coordonnées horodatées du regard et de la souris ;
- **`-info-game.csv`** : le résumé ;
- **6 images PNG** générées à chaque partie : capture d'écran, carte de chaleur souris / regard / les deux, bandes de couleur ;
- **`-heatmap.csv`**, et parfois une **vidéo**.

Ce format a plusieurs défauts :

- **Disque** : chaque partie écrit plusieurs mégaoctets, à cause des images regénérées à chaque fois.
- **Temps de calcul** : ces images sont calculées sur le thread FX à la fin de la partie.
- **Cohérence** : le format n'a pas de numéro de version, son encodage dépend de la plateforme (`Charset.defaultCharset()`), et le nom de dossier utilise un nom de statistiques qui varie d'un jeu à l'autre (« mole », « blocs »…).
- **Données sensibles** : ces données (regard d'enfants) sont potentiellement des données de santé.

Aujourd'hui, la v2 compte les buts en mémoire, mais n'enregistre rien.

## Décision proposée

1. **Une seule écriture par partie** : un fichier JSON UTF-8 versionné, `"format": "gazeplay-stats", "version": 2`, écrit à la fin de la partie par un thread d'arrière-plan. Il contient :
   - jeu : `id` v2, `legacyName` v1, variante, graine ;
   - dates : début et fin ;
   - résultats : buts atteints, buts à atteindre, erreurs, durées entre buts ;
   - flux de regard : `t` en ms depuis le début, `x` et `y` en fraction de la zone de jeu, canal `gaze` ou `mouse`. Le flux est **sous-échantillonné à 30 Hz**, ce qui suffit pour le replay et les cartes de chaleur.
2. **Emplacement** : `<profil>/statistics/<legacyName ou id>/<date>/<horodatage>-session.json`.
   - C'est la même arborescence que la v1. Le dossier porte le nom v1 du jeu (`legacyName`), et non plus son nom de statistiques interne. Ce nom reste stable d'une version à l'autre.
   - Les statistiques des jeux 1.x lancés par le pont restent écrites par la 1.x, dans son format. (Pont retiré le 2026-12-12 : seule une 1.x installée à part écrit encore au format v1.)
3. **Images calculées à l'affichage** : les cartes de chaleur, les captures et les bandes de couleur ne sont plus écrites sur disque. Elles sont calculées quand on ouvre l'écran de statistiques. La capture d'écran disparaît : le replay la remplace.
4. **Lecture de l'historique v1** : l'écran de statistiques lit aussi les `replayData.json` v1 (lecture seule) pour afficher l'historique complet du profil.
5. **Données personnelles** :
   - rien ne sort de la machine ;
   - l'écran de statistiques permet d'**exporter** (zip) et de **supprimer** les données d'un profil (RGPD, phase 5) ;
   - pas d'enregistrement vidéo.
6. **Dépendances** : un lecteur et un écrivain JSON minimal, maison et testé, dans `platform/core`, limité à ce format : pas de dépendance ajoutée.
   - Alternative : `jackson-jr` (≈ 100 Ko), si le lecteur v1 devient trop complexe.

## Conséquences

+ Quelques dizaines de kilo-octets par partie au lieu de plusieurs mégaoctets. Fin de partie instantanée.
+ Replay et cartes de chaleur reconstruits sur un format stable et versionné.
+ L'historique v1 reste visible.
− La v1 ne sait pas lire les statistiques v2. Si l'on revient à la v1, les parties jouées en v2 n'y apparaissent pas, mais rien n'est perdu.
− Les images v1 ne sont plus produites automatiquement : un usage qui ouvrait directement les PNG dans le dossier (export manuel par un thérapeute, par exemple) devra passer par l'export de l'écran de statistiques.

## À valider

- Le sous-échantillonnage à 30 Hz : la v1 gardait tous les échantillons.
- L'abandon des PNG écrits automatiquement.
