---
name: roadmap
description: Faire le point sur la refonte GazePlay v2 et choisir la prochaine tâche (lecture de docs/refonte/ROADMAP.md, PORTING-STATUS.md, ADR en attente, état git). À utiliser pour « où en est-on », « prochaine étape », « continue la refonte », « status ».
---

# Pilotage de la refonte

1. Lire `docs/refonte/ROADMAP.md`, `docs/refonte/PORTING-STATUS.md`, `docs/refonte/adr/README.md`.
2. État du dépôt : `git status --short`, `git log --oneline -10`, branches `refonte/*` (`git branch --list 'refonte/*'`).
3. Déterminer la **phase courante** = première phase dont la sortie n'est pas atteinte.
4. Lister :
   - les cases ☐/◐ de la phase courante ;
   - les ADR au statut « Proposée » qui **bloquent** la phase (elles demandent une décision humaine — les présenter comme questions, ne jamais trancher seul une décision produit ou destructive) ;
   - les indicateurs non mesurés.
5. Proposer **une** prochaine tâche concrète (taille d'une PR), avec : branche `refonte/<sujet>`, fichiers concernés, agents/skills à utiliser, critère de fin.
6. Une fois la tâche faite : cocher la case dans `ROADMAP.md` dans la même PR.
