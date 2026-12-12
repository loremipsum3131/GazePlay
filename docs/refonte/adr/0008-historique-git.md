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

## Mise en œuvre

- 2026-12-12 (décision de l'utilisateur) : la branche `refonte/v2-socle` ne garde que la v2 (`v2/`, `docs/refonte/`, `.claude/`, `scripts/`, CI v2). Le code v1, le site, les annexes et les workflows v1 en sont retirés ; ils restent sur `developMain` et dans l'historique. Le code v1 sert de référence au portage par un worktree en lecture seule (`git worktree add .v1 developMain`).
- Conséquence : `refonte/v2-socle` ne se fusionne **jamais** dans `developMain` (la fusion y supprimerait la v1 livrée). Elle deviendra le contenu initial du nouveau dépôt.
