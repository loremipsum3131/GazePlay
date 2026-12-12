---
name: port-game
description: Migrer un ou plusieurs jeux existants (gazeplay-games / legacy) vers le SDK v2 en conservant le comportement à l'identique. À utiliser pour « porter », « migrer », « convertir » un jeu, ou pour avancer la phase 4 de la roadmap.
---

# Porter un jeu vers le SDK v2

## Pré-requis

- Tous les jeux v1 sont portés et le pont `legacy-bridge` est retiré (2026-12-12) : ce skill sert à reprendre un portage (écart, variante manquante, « WhereIsIt personnalisé »). La référence v1 se lit sur `developMain` (voir `CLAUDE.md`).
- Consulter `docs/refonte/PORTING-STATUS.md` pour l'état et les écarts connus de chaque jeu.

Le code v1 n'est plus dans `refonte/v2-socle` : avant de porter, `git worktree add .v1 developMain` (lecture seule).

## Un seul jeu

Déléguer à l'agent `game-porter` (dans un worktree isolé) avec : le package hérité, le jeu de référence déjà porté, et la consigne « comportement identique ». Puis enchaîner :
1. agent `asset-optimizer` sur `games/<id>/src/main/resources`,
2. agent `java-reviewer` sur le diff,
3. agent `gaze-compat-guardian` si le jeu utilise une mécanique de regard non standard (poursuite, zones dynamiques, multi-cibles).

## Plusieurs jeux

Utiliser le workflow `port-games` (fichier `.claude/workflows/port-games.js`) — uniquement si l'utilisateur a demandé une orchestration multi-agents :
```
Workflow { scriptPath: ".claude/workflows/port-games.js", args: { packages: ["moles", "ninja"] } }
```
Il porte chaque jeu en parallèle (worktrees), optimise ses assets, puis le fait relire ; il ne fusionne rien.

## Critères d'acceptation (tous obligatoires)

- [ ] `./gradlew :games:<id>:check` vert, test de fumée sans fuite
- [ ] Mêmes variantes, mêmes textes, mêmes sons, mêmes règles qu'en v1 (comparer en jouant la v1 installée à part, ou lancée depuis `developMain`, puis le module porté)
- [ ] Aucune dépendance hors SDK ; aucun `new Image`, `addEventFilter(GazeEvent…)`, `MouseEvent` d'interaction, `static` mutable
- [ ] Code v1 lu dans `.v1/` (worktree de `developMain`), jamais modifié ; références i18n/vignette déplacées dans le module
- [ ] Poids des assets avant/après consigné ; `PORTING-STATUS.md` mis à jour
