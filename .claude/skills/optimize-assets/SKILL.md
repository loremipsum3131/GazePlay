---
name: optimize-assets
description: Auditer et réduire le poids des ressources GazePlay (images, sons, GIF), détecter doublons et fichiers inutilisés. À utiliser pour « optimiser le poids », « alléger », « images trop lourdes », « doublons d'assets », ou pour un jeu précis avant/après portage.
---

# Optimisation des ressources

## 1. Audit (lecture seule)

```bash
python3 -I scripts/assets/audit.py <dossier> --repo .            # résumé lisible
python3 -I scripts/assets/audit.py <dossier> --repo . --json > "$SCRATCH/audit.json"
```
Dossiers usuels : `v2/games/<id>/src/main/resources`, `v2/app/src/main/resources`. Les ressources v1 se lisent dans `.v1/` (worktree de `developMain`), jamais modifiées depuis cette branche.

Présente : total, top 10, images surdimensionnées, WAV, doublons, gain estimé.

## 2. Outils

Disponibles par défaut : Python + Pillow, ImageMagick (`convert`). Recommandés (à installer si l'utilisateur accepte) : `pngquant`, `oxipng`, `jpegoptim`, `gifsicle`, `ffmpeg`. Vérifie avec `which` avant de les utiliser ; sinon, se rabattre sur Pillow/ImageMagick.

## 3. Optimiser

Déléguer à l'agent `asset-optimizer` **par périmètre** (un jeu à la fois). Règles et formats autorisés : dans la définition de l'agent (`.claude/agents/asset-optimizer.md`). Points d'attention :
- changer d'extension (`.wav` → `.mp3`, `.png` → `.jpg`) impose de mettre à jour toutes les références dans le code ;
- garder l'original jusqu'à validation visuelle (`scripts/assets/contact-sheet.py`) ;
- les GIF animés volumineux (ex. `data/common/images/back.gif`, 38 Mo) : vérifier l'usage (CSS ?) avant de convertir.

## 4. Vérifier

- `./gradlew check` (les tests qui chargent des ressources doivent passer).
- Lancer le jeu concerné et vérifier visuellement les écrans modifiés.
- Rapporter : poids avant/après, fichiers modifiés/supprimés.
