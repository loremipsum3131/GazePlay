---
name: gaze-check
description: Vérifier la compatibilité eye-tracker (Tobii Windows/Linux, mode souris, EyeTribe) après un changement : tests automatiques, chargement des natifs, simulation de regard, et checklist de validation matérielle. À utiliser pour « est-ce que Tobii marche toujours », « tester l'eye tracker », avant une release, ou après toute modification de la chaîne du regard.
---

# Vérification de compatibilité regard

Référence : `docs/refonte/GAZE-COMPAT.md`.

## 1. Analyse statique

Déléguer à l'agent `gaze-compat-guardian` sur le diff courant. Son verdict (`OK | RISQUE | BLOQUANT`) est reporté tel quel.

## 2. Tests automatiques

Selon l'état du dépôt :

| Si présent | Commande |
|---|---|
| `platform/gaze-api` | `./gradlew :platform:gaze-api:test :platform:gaze-mouse:test :platform:gaze-tobii:test` |
| v1 (worktree `.v1` de `developMain`) | `cd .v1 && ./gradlew :gazeplay-commons:test --tests '*gaze*'` |

## 3. Natifs Tobii (sans matériel)

Vérifie que les natifs attendus sont bien présents dans l'artefact de l'OS courant :
```bash
# v1 : natifs dans le jar JNI
unzip -l "$(find ~/.gradle -name 'TobiiStreamEngineForJava-*.jar' | head -1)" | grep -E 'tobii.*\.(dll|so)'
# v2 : image jpackage
find app/build/jpackage -path '*native*' -name '*tobii*'
```
Attendu : Windows x64 → `tobii_stream_engine.dll` + pont ; Linux x64 → `libtobii_stream_engine.so` + pont ; macOS → aucun (et l'option Tobii masquée dans l'UI).

Puis lancer avec le tracker Tobii **sans matériel** : l'application doit démarrer, signaler l'absence de tracker et rester utilisable à la souris (pas d'exception non gérée dans les logs).

## 4. Simulation

Si `sdk-testkit` existe : `./gradlew :platform:gaze-api:test --tests '*Simulator*'` (rejoue des trajectoires enregistrées).

## 5. Matériel réel

Claude ne peut pas valider le matériel. Produis pour l'utilisateur la checklist du protocole GAZE-COMPAT §4, pré-remplie avec la version, l'OS et les jeux à tester, à consigner dans `docs/refonte/validation/<version>.md`.

## 6. Rapport

```
Analyse statique : OK|RISQUE|BLOQUANT (résumé)
Tests : x/y passés (commande)
Natifs : présents/absents par OS
Démarrage sans matériel : OK/KO
Validation matérielle : requise ? (oui si natifs, conversion de coordonnées, pipeline ou dwell modifiés)
```
