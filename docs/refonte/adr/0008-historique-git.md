# ADR-0008 — Traitement de l'historique git (1,22 Gio)

- Statut : **Proposée — décision requise**
- Date : 2026-12-11

## Contexte

L'historique contient des JRE, des logs et des photos non compressées supprimés depuis.

## Décision

Options :
A. Conserver tel quel (aucun risque, clones lents).
B. Réécrire l'historique (`git filter-repo`) : casse tous les forks/clones et les PR ouvertes.
C. **Recommandé** : nouveau dépôt pour la v2 avec historique réécrit ; l'ancien dépôt archivé en lecture seule.

## Conséquences

Action destructive : jamais sans accord explicite du propriétaire du dépôt.
