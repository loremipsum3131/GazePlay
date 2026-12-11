# ADR-0007 — Budget de poids des ressources

- Statut : **Acceptée**
- Date : 2026-12-11

## Contexte

393 Mo de ressources, dont 38 Mo pour un GIF, 71 Mo d'images > 2 000 px, 27 Mo de WAV, 15 Mo de doublons.

## Décision

- Règles d'encodage de l'agent `asset-optimizer` (formats compatibles JavaFX).
- Contrôle CI : tout nouvel asset > 1 Mo ou image > 2 560 px fait échouer le build sauf exception listée.
- Optimisation réalisée jeu par jeu lors du portage.

## Conséquences

Objectif : ≤ 150 Mo de ressources sans perte visible.
