# ADR-0009 — La v2 est un build Gradle séparé (`v2/`) jusqu'à la bascule

- Statut : **Acceptée**
- Date : 2026-12-11

## Contexte

Le build v1 repose sur Gradle 7.3.3, Groovy, Java 17, des plugins anciens (javafxplugin 0.0.8, SpotBugs 5, Spring Boot 2.7, lombok 6) et des API Gradle supprimées depuis (`mainClassName`, conventions de projet, etc.). Le faire passer à Gradle 9 + Java 25 d'un bloc casserait la capacité à livrer la v1 pendant toute la durée de la refonte. Par ailleurs, l'ADR-0008 prévoit de publier la v2 dans un nouveau dépôt.

## Décision

- La v2 est développée dans le dossier `v2/` du dépôt, comme **build Gradle autonome** : son propre `settings.gradle.kts`, son wrapper (Gradle 9.9.4), son catalogue `v2/gradle/libs.versions.toml`, ses convention plugins `v2/build-logic/`.
- Toolchain **Java 25** (LTS) provisionnée automatiquement par Gradle (plugin foojay), JavaFX **25.0.x** depuis Maven Central.
- La v1 reste à la racine, inchangée dans sa structure, et continue d'être livrée.
- Pendant la transition, `legacy-bridge` (phase 3) consomme les jars v1 produits par le build v1 (`./gradlew installDist` à la racine → `build/install/gazeplay/lib`), déclarés comme dépendances fichiers ; un *composite build* est impossible puisque les deux builds n'utilisent pas la même version de Gradle. Pas de `mavenLocal`.
- À la bascule (phase 6), le contenu de `v2/` devient la racine du nouveau dépôt (ADR-0008).

## Conséquences

+ Aucun risque pour la v1 ; la v2 démarre sur un socle propre et moderne.
+ Migration du dépôt (ADR-0008) triviale : `v2/` est déjà autonome.
− Deux builds coexistent temporairement : la CI exécute les deux ; les commandes v2 se lancent depuis `v2/` (`cd v2 && ./gradlew …`).
− L'arborescence cible de `ARCHITECTURE.md` (`platform/`, `app/`, `games/`) s'entend **relativement à `v2/`**.

> Note (2026-12-12) : le module `legacy-bridge` cité ici a été retiré (ADR-0010 « Retirée »).
