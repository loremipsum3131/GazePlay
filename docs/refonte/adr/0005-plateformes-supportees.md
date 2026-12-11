# ADR-0005 — Plateformes supportées

- Statut : **Proposée — décision produit requise**
- Date : 2026-12-11

## Contexte

v1 livre Windows x64/x86, Linux x64, macOS (x64), ARM ; plus des variantes AFSR/BERA dupliquées.

## Décision

Proposition :
- Tier 1 (CI + validation matérielle) : Windows x64, Linux x64.
- Tier 2 (CI, mode souris) : macOS arm64 + x64.
- Tier 3 (best effort) : Linux ARM64.
- **Windows x86 (32 bits) abandonné** : le JDK 25 supprime le port x86 32 bits (JEP 503). Garder le 32 bits imposerait de rester sur Java 21 et de renoncer à l'API FFM stable (ADR-0001, ADR-0003). Les utilisateurs 32 bits restent sur la dernière v1.
- AFSR/BERA : un seul binaire + profil de distribution.

## Conséquences

À valider par le porteur du projet (utilisateurs encore sur Windows 32 bits ?).
