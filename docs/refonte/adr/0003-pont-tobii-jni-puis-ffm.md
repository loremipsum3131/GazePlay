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
