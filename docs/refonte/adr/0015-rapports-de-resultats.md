# ADR-0015 — Rapports de résultats des jeux (évaluations)

- Statut : **Proposée** (implémentée sur `refonte/v2-sdk-extensions-2`, en attente de validation : données personnelles de santé)
- Date : 2026-12-12
- Complète : [ADR-0011](0011-format-des-statistiques.md) (statistiques), [ADR-0012](0012-confidentialite-des-statistiques.md) (enregistrement et conservation)

## Pourquoi cette ADR demande l'attention de l'utilisateur

gazeplayEval sert à **évaluer** une personne en situation de polyhandicap (compréhension de mots, d'images, de sons). Son rapport dit, item par item, ce que la personne a compris ou non : c'est une **donnée de santé** au sens du RGPD (art. 9), plus sensible encore que la trace du regard, parce qu'elle est directement interprétable. La v1 y ajoutait l'identité complète de la personne. Le choix du format, de l'emplacement, du contenu et de la durée de conservation engage donc la responsabilité de ceux qui distribuent et utilisent GazePlay. L'approbation anticipée des recommandations ne couvre pas ce point.

## Contexte

En v1, à la fin d'une évaluation, `GazeplayEval.finalStats` écrit selon la clé `Output` du `config.json` de l'évaluation :

- `csv` : un fichier texte nommé `.csv` mais qui n'en est pas un (lignes « Nom de l'évaluation : … »), en **UTF-16** ;
- `xls` : un classeur Excel `.xlsx` construit avec **Apache POI** (≈ 15 Mo de dépendances, historique de vulnérabilités sur les fichiers lus) ;
- `all` : les deux.

Les fichiers vont dans le dossier des statistiques du jour (`statistics/<jeu>/<date>/`), avec un séparateur `\\` codé en dur (faux sous Linux et macOS : le fichier atterrit à côté du dossier, avec des `\` dans son nom). Les erreurs finissent en `printStackTrace`.

Contenu v1 : nom de l'évaluation, date, durée, nombre d'images et de sons, items ajoutés à la main, puis pour chaque item les deux images (nom, description), le son (nom, description) et le résultat (`Correct`/`Incorrect`), enfin les scores par catégorie (`score / max`). Si `Anonymous` vaut `false`, la v1 y ajoute le **profil de la personne** lu dans `config.json` (`Profil`) : **nom, prénom, genre, âge, date de naissance, lieu de naissance**.

gazeplayEvalTest (démonstration avec deux items fournis) n'écrit aucun rapport.

## Décision proposée

1. **API** : `ctx.report().save(lignes, résultat -> …)` (`Report`, SDK). Le jeu fournit un tableau de cellules texte ; la plateforme l'écrit. Un jeu n'écrit jamais de fichier lui-même.
2. **Format : CSV**, plus de XLSX ni d'Apache POI.
   - UTF-8 avec marque d'ordre d'octets (BOM), pour que les tableurs affichent les accents ;
   - séparateur **point-virgule** : celui qu'Excel et LibreOffice attendent en français (la virgule y est le séparateur décimal) ; cellules entre guillemets si besoin (RFC 4180 pour le reste), fins de ligne CRLF ;
   - **injection de formules** neutralisée : une cellule qui commence par `=`, `+`, `-`, `@`, une tabulation ou un retour chariot, et qui n'est pas un nombre, est préfixée par `'` ;
   - bornes : 10 000 lignes, 64 cellules par ligne, 4 096 caractères par cellule.
3. **Emplacement** : `<profil>/statistics/<legacyName ou id>/<aaaa-mm-jj>/<aaaa-mm-jj-HH-mm-ss>[-n]-report.csv`, à côté des parties (ADR-0011), écrit en arrière-plan sur le fil d'écriture des statistiques, de façon atomique, avec le même confinement (aucun lien suivi sous le dossier du profil).
4. **Mêmes protections que les statistiques** :
   - **`STATS_RECORDING = none`** : aucun rapport n'est écrit ; le jeu reçoit `NOT_RECORDED` et peut le dire à l'aidant. `summary` et `full` écrivent le rapport (il ne contient aucune position du regard) ;
   - **conservation** (`STATS_RETENTION_DAYS`) : la purge supprime aussi les `-report.csv` plus anciens que la durée choisie (horodatage du nom) ;
   - **export (zip) et suppression** de l'écran Statistiques : les rapports en font partie, puisqu'ils sont dans le même dossier. Les textes d'avertissement le disent désormais (« traces du regard et rapports de résultats compris ») ;
   - rien ne sort de la machine.
5. **Minimisation** (art. 5 RGPD) : le rapport ne contient **aucune identité**. Le portage de gazeplayEval **ignore** les clés `Anonymous` et `Profil` du `config.json` : la personne est déjà identifiée par son profil GazePlay, dans le dossier duquel le rapport est rangé. Le rapport garde ce qui sert à lire les résultats : nom de l'évaluation, date, durée, nombre d'items, items ajoutés ou retirés à la main par l'aidant, pour chaque item les noms et descriptions des images et du son et le résultat, les scores. La documentation du SDK (`Report`) interdit d'y mettre une identité.
6. **`Output`** du `config.json` : `csv`, `xls` et `all` produisent tous le même CSV ; une valeur absente ou inconnue n'écrit rien, comme en v1.

## Conséquences

+ Plus d'Apache POI : dépendance lourde et surface d'attaque en moins ; un format lisible par tout tableur et par un humain.
+ Les rapports suivent automatiquement les règles déjà validées pour les statistiques (enregistrement, conservation, export, suppression).
+ Le rapport ne peut plus révéler l'identité de la personne s'il est copié hors de son profil.
− Les évaluateurs qui recopiaient l'identité depuis le rapport v1 devront l'associer eux-mêmes (nom du profil, ou dossier exporté).
− Un `config.json` v1 avec `Profil` rempli garde ces données sur le disque de l'utilisateur (dans `FILE_DIR/evals/`) : GazePlay ne les lit pas, mais ne les efface pas non plus. À signaler dans la documentation des évaluations.
− Les rapports ne sont pas encore **affichés** par l'écran Statistiques (seulement exportés et supprimés avec le reste).
− Les rapports v1 (`.csv` UTF-16 et `.xlsx`) restent où ils sont : la purge, qui ne vise que les noms v2, ne les touche pas (même règle que l'ADR-0012 §3).

## À valider

1. **Aucune identité dans le rapport** (clés `Profil` et `Anonymous` ignorées). Alternative : accepter un pseudonyme ou des initiales saisis dans `config.json`.
2. **`STATS_RECORDING = none` bloque aussi les rapports.** Alternative : un réglage distinct « rapports d'évaluation », si une structure veut les rapports sans aucune statistique.
3. **La conservation s'applique aux rapports** comme aux parties v2.
4. **Séparateur point-virgule** (tableurs en français) plutôt que virgule (tableurs en anglais).
5. **Abandon du XLSX** : `xls` et `all` deviennent des CSV.
6. **Affichage des rapports dans l'écran Statistiques** : à faire plus tard (liste des rapports du profil, ouverture avec l'application du système).
