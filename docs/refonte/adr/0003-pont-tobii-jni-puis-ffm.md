# ADR-0003 — Tobii : backend JNI hérité par défaut, backend FFM en option

- Statut : **Acceptée**
- Date : 2026-12-11

## Contexte

La lib JNI `TobiiStreamEngineForJava:5.0` fonctionne mais : polling 10 ms, erreurs avalées (`{0.5,0.5}`), pas de macOS, maintenance arrêtée (2020), hébergée sur jitpack.

## Décision

- `gaze-tobii` expose deux backends derrière la même `GazeSource` : `jni` (la lib existante, **par défaut**) et `ffm` (appel direct de `tobii_stream_engine` via Foreign Function & Memory API, abonnement par callback `tobii_gaze_point_subscribe`, gestion de la validité et de la reconnexion).
- Bascule du défaut vers `ffm` uniquement après validation matérielle (protocole GAZE-COMPAT §4) sur Windows et Linux.
- Le jar JNI est rapatrié dans un dépôt Maven contrôlé (ou vendorisé avec checksum) pour ne plus dépendre de jitpack.
- Vérifier les conditions de redistribution des binaires Tobii.

## Conséquences

+ Zéro régression au départ, puis meilleure latence/robustesse.
− Deux backends à maintenir pendant la transition.

## État d'avancement

- **2026-12-11 — backend FFM implémenté, désactivé par défaut** (branche `refonte/v2-tobii-ffm`).
  - Classe `TobiiFfmGazeSource` (`v2/platform/gaze-tobii`), activée par `--tobii-backend ffm` ou `-Dgazeplay.tobii.backend=ffm`. Le défaut reste `jni`, inchangé.
  - Elle appelle directement le même binaire Stream Engine que la v1, extrait du jar JNI avec vérification SHA-256 dans un dossier privé de la v2 : Linux 3.0.4.6031, Windows 2.0.2.2335.
  - Elle s'abonne par callback (`tobii_gaze_point_subscribe`), utilise le drapeau de validité de Tobii et gère la reconnexion après un débranchement.
  - Détails, signatures C, comparaison avec la JNI et liste de vérifications : GAZE-COMPAT §4 ter.
- Vérifié sans matériel sous Linux x64 : chargement réel, liaison de toutes les fonctions, absence de tracker (`UNAVAILABLE`, aucune fuite), suite de contrat.
- **Reste à faire avant de basculer le défaut** :
  - validation matérielle sous Windows et Linux (GAZE-COMPAT §4 et §4 ter) ; la DLL Windows n'a encore jamais été exécutée par ce backend ;
  - verdict de `gaze-compat-guardian` ;
  - conditions de redistribution des binaires Tobii ;
  - passage éventuel à une version officielle à jour, qui corrigerait la pile exécutable du `.so`. Une version 4.x demande d'adapter la signature de `tobii_device_create`.
- Non fait : rapatriement du jar JNI hors de jitpack. Le backend FFM en dépend encore, pour le binaire.
