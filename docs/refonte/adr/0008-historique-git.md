# ADR-0008 — Traitement de l'historique git (1,22 Gio)

- Statut : **Acceptée — option C** (validée le 2026-12-11)
- Date : 2026-12-11

## Contexte

L'historique contient des JRE, des logs et des photos non compressées supprimés depuis.

## Décision

Options :
A. Conserver tel quel (aucun risque, clones lents).
B. Réécrire l'historique (`git filter-repo`) : casse tous les forks/clones et les PR ouvertes.
C. **Recommandé** : nouveau dépôt pour la v2 avec historique réécrit ; l'ancien dépôt archivé en lecture seule.

## Conséquences

Option C retenue : la v2 sera publiée dans un nouveau dépôt à l'historique nettoyé ; l'ancien dépôt sera archivé en lecture seule. Mise en œuvre en phase 6 ; la création du dépôt distant et l'archivage restent des actions à confirmer au moment de les exécuter.
