---
name: revue
description: Revue complète d'un changement GazePlay avant PR/merge (correction, JavaFX/mémoire, compatibilité eye-tracker, sécurité, build, conformité CLAUDE.md). À utiliser pour « relis », « review », « prêt à merger ? », ou avant toute PR. Argument optionnel : base de comparaison ou numéro de PR.
---

# Revue GazePlay

## 1. Cadrer

```bash
BASE=${ARG:-refonte/v2-socle}
git fetch -q origin 2>/dev/null || true
git diff --stat "$BASE"...HEAD
git diff --name-only "$BASE"...HEAD
```
Si l'argument est un numéro de PR : `gh pr diff <n>` / `gh pr view <n>`.

## 2. Vérifications mécaniques (toujours)

```bash
./gradlew check            # build + tests + qualité
```
Rapporte le résultat exact (succès, ou tâches en échec avec l'extrait d'erreur).

## 3. Relectures spécialisées (selon les fichiers touchés)

Lance en parallèle, sur le même diff, les agents pertinents :

| Fichiers touchés | Agent |
|---|---|
| tout `.java` | `java-reviewer` |
| `gaze*`, `GazeEvent`, `devicemanager`, natifs, config `EYE_TRACKER`, lanceur de jeux | `gaze-compat-guardian` |
| `*.gradle*`, `build-logic/`, `.github/`, scripts de lancement, chargement natif, accès fichiers/réseau/processus, dépendances | `security-auditor` (+ `build-engineer` pour avis build) |
| `src/main/resources/**` images/sons | `asset-optimizer` en mode audit (lecture seule : demander uniquement le rapport) |

Pour une revue très large ou critique (release), le workflow `.claude/workflows/review-changes.js` fait la même chose avec vérification adversariale de chaque constat — uniquement si l'utilisateur demande une orchestration multi-agents.

## 4. Conformité projet

Vérifie en plus, toi-même :
- règles de dépendance entre modules (`docs/refonte/ARCHITECTURE.md` §3) ;
- pas de changement de gameplay dans un portage ;
- ROADMAP / PORTING-STATUS / ADR mis à jour si la PR fait avancer ou modifie une décision ;
- messages de commit clairs (impératif, portée : `gaze:`, `sdk:`, `game(bubbles):`, `build:`, `docs:`).

## 5. Restituer

Ne rapporte que les constats **vérifiés** (relis le code cité), triés : BLOQUANT, MAJEUR, MINEUR. Termine par un verdict : `PRÊT`, `PRÊT AVEC RÉSERVES`, ou `À REPRENDRE`, et la liste des tests manuels éventuels (matériel Tobii).
