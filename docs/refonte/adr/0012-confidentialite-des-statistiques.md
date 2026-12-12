# ADR-0012 — Enregistrement et conservation des statistiques par profil

- Statut : **Acceptée** (validée par l'utilisateur le 2026-12-12)
- Date : 2026-12-12
- Complète : [ADR-0011](0011-format-des-statistiques.md) (format et stockage des statistiques v2)

## Contexte

L'ADR-0011 enregistre, à chaque partie v2, un fichier `-session.json` qui contient les résultats et la trace du regard et de la souris, sous-échantillonnée à 30 Hz. Comme en v1, ces fichiers sont gardés sans limite de durée.

Or une trace de regard d'enfant en situation de polyhandicap est une **donnée de santé potentielle**. Elle peut révéler un trouble visuel, attentionnel ou moteur, et son évolution dans le temps. Le RGPD demande alors trois choses :

- **minimisation** : ne collecter que ce qui sert ;
- **limitation de la conservation** : fixer une durée ;
- **information** de la personne concernée ou de son représentant légal.

Aujourd'hui, la seule protection est la suppression manuelle de l'écran Statistiques (ADR-0011 §5).

Les besoins varient d'un usage à l'autre :

- un thérapeute qui suit l'évolution d'un enfant veut la trace complète ;
- une famille ou une école veut parfois seulement savoir si l'enfant a joué ;
- une structure peut avoir une politique de conservation à respecter.

Le réglage doit donc se faire **par profil**, comme les autres réglages.

## Décision proposée

### 1. Réglage « Enregistrement des parties » (`STATS_RECORDING`)

| Valeur | Libellé | Ce qui est écrit |
|---|---|---|
| `full` (**défaut**, parité v1) | Trace complète du regard | le fichier de l'ADR-0011, avec `samples` et `points` |
| `summary` | Résumé seul | jeu, variante, graine, dates, taille de la zone, buts atteints et à atteindre, erreurs, durées entre buts ; **ni `samples` ni `points`** |
| `none` | Rien | aucun fichier |

- **Pas de coût en mode `summary` ou `none`** : la session ne demande même pas les positions au service de regard (`FxGazeService.record` n'est pas appelé). Aucun écouteur supplémentaire, aucune mémoire.
- **Mode `none`** : `StatsService.save` n'est jamais appelé, donc aucun dossier n'est créé.
- **Format** : la version reste 2. Un fichier v2 sans `samples` ni `points` est valide. Il se lit avec une trace marquée « non enregistrée » (`GazeTrace.recorded() == false`), ce qui la distingue d'une trace enregistrée mais vide. L'écran Statistiques affiche alors « Pas de trace du regard enregistrée (résumé seul) », sans carte de chaleur ni replay.
- **Moment d'application** : le réglage s'applique à la prochaine partie lancée, comme les autres réglages.
- **Limite** : les jeux 1.x lancés par le pont (ADR-0010) enregistrent toujours comme la 1.x, qui n'a pas d'équivalent. L'écran de réglages le dit. (Pont retiré le 2026-12-12 : la limite ne concerne plus qu'une 1.x installée à part et utilisée avec le même profil.)

### 2. Conservation (`STATS_RETENTION_DAYS`)

- **Valeurs** : illimitée (`0`, **défaut**, parité v1), 30, 90 ou 365 jours.
  - L'écran propose ces quatre valeurs.
  - Une autre valeur écrite à la main (1 à 3650) est respectée et affichée telle quelle.
  - Une valeur invalide, négative ou supérieure à 3650 est lue comme illimitée : une faute de frappe ne supprime jamais rien.
- **Purge automatique** :
  - **quand** : au démarrage, une fois le profil choisi, pour ce profil ;
  - **où** : en arrière-plan, sur l'exécuteur d'écritures de `StatsService`. La purge passe donc après les écritures déjà demandées et avant les suivantes, comme `deleteAll`. `close()` l'attend, dans la limite déjà fixée.
- **Ce qui est supprimé** : uniquement les fichiers v2 `<horodatage>-session.json`, rangés dans `<jeu>/<aaaa-mm-jj>/`, dont l'horodatage du nom est antérieur à « maintenant − N jours ».
  - L'horodatage est le début de la partie, en heure locale : aucun fichier n'est lu.
  - Seuls les dossiers de jour et de jeu **que la purge a vidés** sont supprimés ensuite.
  - Un fichier au nom inconnu et un dossier vide laissé par quelqu'un d'autre restent en place.
- **Confinement** : le même que `deleteAll`.
  - Si le dossier des statistiques est un lien, ou s'il mène hors de `~/GazePlay`, la purge est refusée.
  - Les liens symboliques ne sont jamais suivis ni supprimés.
  - Chaque chemin supprimé est vérifié dans le dossier.
  - Un fichier qui ne peut pas être supprimé est journalisé, puis ignoré.
  - Le nombre de fichiers supprimés et la date limite sont journalisés (SLF4J).
- **Réglage réduit en cours de session** : la purge n'est pas immédiate, elle a lieu au prochain démarrage. Le réglage s'enregistre ainsi sans suppression massive par surprise, et l'écran de réglages l'annonce.

### 3. Les fichiers v1 ne sont pas purgés (défaut prudent : non)

Question : la purge doit-elle aussi supprimer les `-replayData.json` v1 et ce qui les accompagne (PNG, CSV, vidéo) ?

Réponse proposée : **non**. Voici pourquoi :

1. **La 1.x écrit encore dans ce dossier.** Les jeux non portés sont lancés par la 1.x (ADR-0010) et y enregistrent leurs statistiques au format v1. Le réglage v2 ne gouverne pas cet enregistrement. Purger les fichiers v1 supprimerait donc les données d'un logiciel que le réglage ne contrôle pas, alors même qu'il continue d'en produire.
2. **Le format v1 n'est pas sûr à dater ni à délimiter.** Une partie v1 compte jusqu'à huit fichiers aux noms variables, et parfois une vidéo. Le dossier de jeu porte un nom de statistiques interne qui change d'un jeu à l'autre. Supprimer « la partie » sans supprimer autre chose demande des règles fragiles. Une erreur est irréversible.
3. **L'utilisateur peut revenir à la 1.x.** L'ADR-0011 garantit que rien n'est perdu dans ce cas. Une purge v1 automatique, activée en v2, romprait cette promesse sans que l'utilisateur 1.x le voie.
4. **Des usages s'appuient sur ces fichiers.** Des thérapeutes copient directement les PNG v1 (ADR-0011, conséquences). Ils peuvent avoir choisi une durée pour les nouvelles parties v2 sans vouloir perdre l'historique.
5. **La suppression des fichiers v1 reste possible**, de façon explicite et confirmée : l'écran Statistiques supprime tout le profil, v1 compris.

**Évolution possible** (non implémentée) : une case « appliquer aussi aux statistiques GazePlay 1.x », décochée par défaut. Elle ne vaudrait que pour les fichiers v1 reconnus (`-replayData.json` et fichiers de même horodatage dans le même dossier de jour), datés par leur nom.

### 4. Avertissement à l'export

Le bouton « Exporter (zip) » ne choisit plus directement le fichier. Il affiche d'abord, à chaque fois, l'avertissement suivant :

> Le zip contiendra les statistiques de ce profil, traces du regard comprises : des données personnelles sensibles, non chiffrées. À conserver en lieu sûr et à ne partager qu'avec l'accord du joueur ou de son représentant légal.

Deux boutons suivent : « Choisir le fichier » et « Annuler ». Il n'y a pas de délai : l'export ne détruit rien. Un export chiffré (mot de passe) est écarté pour l'instant. Il faudrait gérer le mot de passe et un format zip chiffré que tous les systèmes savent ouvrir.

### 5. Mention dans l'écran Statistiques

En tête d'écran, en permanence, une ligne rappelle le réglage du profil :

> Enregistrement : Trace complète du regard. Conservation : Sans limite. Ces données, qui peuvent relever de la santé, restent sur cet ordinateur. Ces choix se modifient dans les Réglages.

### 6. Clés de configuration

Les deux clés vont dans le `GazePlay.properties` **du profil** : `~/GazePlay/GazePlay.properties` pour le profil par défaut, `~/GazePlay/profiles/<nom>/GazePlay.properties` sinon.

| Clé | Valeurs | Défaut | Valeur absente, inconnue ou invalide |
|---|---|---|---|
| `STATS_RECORDING` | `full`, `summary`, `none` (casse et espaces ignorés) | `full` | `full` |
| `STATS_RETENTION_DAYS` | entier de jours, `0` = illimitée ; l'écran propose 0, 30, 90, 365 | `0` | `0` |

- **Lecture** : `LegacySettingsReader`, vers `AppSettings.statistics()` (`StatsPolicy`).
- **Écriture** : écran de réglages, nouvelle section « Statistiques », puis `ProfileSettings.save` et `SettingsWriter`. Seules les clés modifiées sont écrites, le fichier `.bak` est créé avant la première écriture v2, et les autres clés sont conservées.

**Comportement de la v1 face à ces clés** (vérifié dans le code et par l'essai) :

- La v1 (`ConfigurationSource.createFromPropertiesResource`) charge **toutes** les clés du fichier dans un `Properties`. Elle les passe à `ConfigFactory.create(ApplicationConfig.class, properties)` (OWNER 1.0.12, `Mutable` + `Accessible`).
- À chaque modification, `Configuration.saveConfig` réécrit le fichier avec `applicationConfig.store(...)`, qui écrit **toutes** les propriétés chargées, inconnues comprises.
- Essai avec OWNER 1.0.12 : un fichier contenant `STATS_RECORDING=summary` et `STATS_RETENTION_DAYS=90`, suivi d'un `setProperty("FIXATION_LENGTH", …)` puis d'un `store`, garde les deux clés.
- **La v1 conserve donc les clés v2** et les ignore : elles n'ont aucun effet sur la 1.x.
- Seule réserve, qui existe déjà : si la v1 ne parvient pas à lire le fichier (erreur d'E/S), elle repart d'un `Properties` vide et sa prochaine écriture efface toutes les clés. Les clés v2 retombent alors sur leurs défauts de parité v1, c'est-à-dire tout enregistrer sans limite. C'est acceptable, et le `.bak` écrit par la v2 garde la version précédente.

## Conséquences

+ Chaque profil choisit ce qui est enregistré et combien de temps : minimisation et limitation de la conservation (RGPD art. 5).
+ Le mode « résumé » ne coûte rien pendant la partie et produit des fichiers de quelques centaines d'octets.
+ L'utilisateur est informé à l'endroit où il voit les données (écran Statistiques) et au moment où elles sortent de GazePlay (export).
+ Les défauts ne changent rien pour qui ne touche pas au réglage : parité v1.
− Les jeux 1.x du pont ne respectent pas le réglage tant qu'ils ne sont pas portés. (Pont retiré le 2026-12-12 : seule une 1.x installée à part l'ignore.)
− Une partie enregistrée en « résumé » n'aura jamais de carte de chaleur ni de replay. Ce n'est pas rattrapable.
− Avec une conservation limitée, les fichiers v1 restent : l'espace et la sensibilité de l'historique v1 demeurent, jusqu'à leur suppression manuelle.

## À valider

1. **Défauts de parité v1** : `STATS_RECORDING=full` et `STATS_RETENTION_DAYS=0` (illimitée). Faut-il plutôt un défaut protecteur pour les **nouveaux** profils, par exemple `summary` ou 365 jours ? Cela changerait le comportement attendu par les thérapeutes.
2. **Fichiers v1 non purgés** (§3), défaut prudent. L'option « aussi les fichiers 1.x » reste à décider plus tard.
3. **Purge au démarrage seulement**, pas au moment où le réglage change ; elle ne touche que le profil choisi. Les autres profils sont purgés quand ils sont utilisés.
4. **Durées proposées** : 30, 90 ou 365 jours, avec acceptation d'une autre valeur écrite à la main (1 à 3650).
5. **Valeur inconnue de `STATS_RECORDING` lue comme `full`** (parité v1) plutôt que comme `summary` (prudence). Une faute de frappe enregistre alors plus que voulu.
6. **Âge calculé sur l'horodatage du nom de fichier** (début de partie, heure locale) plutôt que sur la date de modification du fichier : la date de modification change à la copie ou à la restauration.
7. **Avertissement d'export à chaque export**, sans chiffrement du zip pour l'instant.
