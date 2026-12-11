# ADR-0002 — Une seule JVM, suppression de Spring Boot

- Statut : **Acceptée**
- Date : 2026-12-11

## Contexte

Chaque partie démarre une nouvelle JVM (Spring Boot + JavaFX + Tobii), avec `sleep(6000)`. Spring sert uniquement d'injection de dépendances via un `ApplicationContext` statique.

## Décision

- Les jeux s'exécutent dans le processus principal, isolés par un `GameScope` qui libère toutes les ressources.
- Assemblage manuel (constructeurs) dans un `AppComposition` ; picocli seul pour la CLI.
- Test de non-fuite systématique (`sdk-testkit`).

## Conséquences

+ Lancement d'un jeu < 1 s visé (≈ 6 s aujourd'hui), mémoire divisée, tracker initialisé une fois.
− Une fuite dans un jeu affecte la session : d'où le scope obligatoire et les tests de fuite.
