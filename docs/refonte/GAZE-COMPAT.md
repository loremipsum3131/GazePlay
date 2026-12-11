# Contrat de compatibilité eye-tracker

> **Règle d'or : aucune version ne sort si un dispositif fonctionnant en v1 ne fonctionne plus.**
> Toute modification de la chaîne du regard passe par l'agent `gaze-compat-guardian`.

## 1. Matrice de support à préserver

| Dispositif | Windows x64 | Linux x64 | macOS | Mécanisme v1 | v2 |
|---|---|---|---|---|---|
| Souris / curseur piloté (Tobii Dynavox Computer Control, Windows Eye Control, Smartbox, etc.) | ✅ | ✅ | ✅ | événements souris JavaFX | `gaze-mouse` — **identique** |
| Tobii Stream Engine (4C, Eye Tracker 5, EyeX, IS4/IS5…) | ✅ | ✅ (pilotes Tobii Linux) | ❌ | JNI `TobiiStreamEngineForJava:5.0`, polling 10 ms | `gaze-tobii` backend **JNI hérité par défaut**, backend FFM derrière option jusqu'à validation matérielle |
| Windows x86 (32 bits) + Tobii | ✅ | — | — | natifs x86 du jar | à décider (ADR-0005) |
| EyeTribe | ✅ | ✅ | ✅ | `eyetribe-java` (serveur local) | `gaze-eyetribe` optionnel, déprécié (ADR) |

## 2. Invariants (testés)

1. **Coordonnées** : ratio Tobii `(rx, ry)` → `x = rx × largeurÉcran + xÉcran`, `y = ry × hauteurÉcran + yÉcran`, avec l'écran **courant** de la fenêtre.
2. **Événements** : `GAZE_ENTERED` à l'entrée dans les bornes d'une cible, `GAZE_MOVED` tant qu'on y reste, `GAZE_EXITED` à la sortie, à la désactivation ou au retrait de la cible.
3. **Fixation** : une action « dwell » se déclenche après `FIXATION_LENGTH` ms continues sur la cible (valeur du profil) ; la jauge de progression suit la même durée.
4. **Cibles désactivées** (`isDisable()`) et invisibles : ne reçoivent rien.
5. **Absence de tracker** : l'application démarre, signale le problème, bascule proposée vers la souris ; jamais de blocage du thread JavaFX.
6. **Tracker figé** : séquence `0.5, 0.5` constante > 2 s ⇒ alerte (c'est le symptôme d'une erreur avalée par la lib JNI).
7. **Configuration** : `EYE_TRACKER=mouse_control|tobii|eyetribe` relu tel quel ; aucune perte de réglage à la mise à jour.
   - Constat v1 : depuis 2022 (commit `bddc3f1e8`) le code lit `EYE_TRACKER` / `FIXATION_LENGTH` (défauts `tobii` / 2000 ms) ; les fichiers plus anciens utilisent `EYETRACKER` / `FIXATIONLENGTH`, **ignorés silencieusement** aujourd'hui. La migration v2 lit les deux formes (la forme récente prime) et réécrit la forme récente.
8. **Replay** : les sessions enregistrées en v1 restent rejouables (import).

## 3. Tests

| Niveau | Contenu | Quand |
|---|---|---|
| Unitaires `gaze-api` | conversions, multi-écran, dwell, entrées/sorties, cible désactivée/retirée | chaque build |
| Contrat `GazeSourceContractTest` | suite abstraite que **chaque** source doit passer (start/stop idempotents, pas d'exception à l'absence de matériel, échantillons horodatés monotones) | chaque build |
| `GazeSimulator` | rejoue des trajectoires (dont des enregistrements réels v1) dans le pipeline | chaque build |
| Natifs | chargement des `.dll`/`.so` sur runner Windows et Linux (sans matériel : init doit échouer proprement) | CI matrice |
| Matériel réel | protocole §4 | avant chaque release |

## 4. Protocole de validation matérielle (avant release)

Pour chaque couple (OS, tracker) disponible :
1. Installer depuis l'installeur de la release candidate sur une machine propre.
2. Calibrer avec l'outil Tobii, lancer GazePlay, sélectionner le tracker.
3. Vérifier : le pointeur de regard suit l'œil sur les 4 coins et le centre ; en multi-écran, déplacer la fenêtre sur l'écran secondaire et revérifier.
4. Jouer 2 minutes à : un jeu de visée (bubbles), un jeu de sélection (whereisit), un jeu à fixation longue (memory).
5. Débrancher le tracker en cours de partie : alerte affichée, pas de plantage ; rebrancher : reprise.
6. Consigner le résultat dans `docs/refonte/validation/<version>.md` (OS, modèle, firmware, pilote, résultat, captures).

## 4 bis. Comportement observé de la bibliothèque JNI héritée (2026-12-11, Linux x64, sans tracker)

- Au premier appel, elle copie ses natifs dans `user.home/.tobiiStreamEngineForJava` puis les charge.
- Sans tracker, l'initialisation échoue (code `-2`, visible seulement dans sa sortie console) **sans exception ni indicateur** ; chaque appel renvoie ensuite `{0.5, 0.5}`. Le champ interne `errorReported` reste `false` : seule la détection de position figée permet de savoir que le tracker est absent.
- `libtobii_stream_engine.so` est livrée avec une **pile exécutable** (la JVM affiche « might have disabled stack guard ») : point à traiter dans le backend FFM (bibliothèque officielle Tobii à jour).
- v2 (`TobiiJniGazeSource`) : position figée ≥ 2 s ⇒ statut `UNAVAILABLE` et échantillons invalides, vérifié par un test d'intégration qui exécute la vraie bibliothèque (`LegacyJniBridgeIntegrationTest`).

## 5. Natifs et licences

- Les binaires `tobii_stream_engine` sont distribués par Tobii sous licence propre : vérifier les conditions de redistribution avant de changer de mode de distribution (ADR-0003).
- Emplacement : `app/lib/native/<os>-<arch>/`, chargés par chemin absolu depuis le dossier d'installation, jamais depuis le répertoire courant ni un dossier inscriptible par tous.
- Linux : installation des pilotes/règles udev par le paquet `.deb`/`.rpm` (post-install) ou documentée ; plus de script interactif au lancement, plus de `chmod 777`.
