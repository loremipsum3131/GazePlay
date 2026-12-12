# Décisions d'architecture (ADR)

| N° | Titre | Statut |
|---|---|---|
| [0001](0001-rester-sur-java-javafx.md) | Rester sur Java + JavaFX, monter en LTS récente | Acceptée |
| [0002](0002-une-seule-jvm-sans-spring.md) | Une seule JVM, suppression de Spring Boot | Acceptée |
| [0003](0003-pont-tobii-jni-puis-ffm.md) | Tobii : backend JNI hérité par défaut, backend FFM en option | Acceptée |
| [0004](0004-un-module-par-jeu-serviceloader.md) | Un module Gradle par jeu, enregistrement par annotation + ServiceLoader | Acceptée |
| [0005](0005-plateformes-supportees.md) | Plateformes supportées | Acceptée |
| [0006](0006-packaging-jlink-jpackage.md) | Packaging par jlink + jpackage, CI matricielle, signature | Acceptée |
| [0007](0007-ressources-optimisees.md) | Budget de poids des ressources | Acceptée |
| [0008](0008-historique-git.md) | Traitement de l'historique git (1,22 Gio) | Acceptée (option C) |
| [0009](0009-build-v2-separe.md) | La v2 est un build Gradle séparé (`v2/`) jusqu'à la bascule | Acceptée |
| [0010](0010-pont-legacy-hors-processus.md) | Le pont legacy lance la distribution 1.x dans son propre processus | Retirée (2026-12-12, décision de l'utilisateur : tous les jeux portés ; données partagées avec la 1.x conservées) |
| [0011](0011-format-des-statistiques.md) | Format et stockage des statistiques v2 | Acceptée |
| [0012](0012-confidentialite-des-statistiques.md) | Enregistrement et conservation des statistiques par profil | Acceptée |
| [0014](0014-donnees-des-jeux-par-profil.md) | Données persistantes des jeux, par profil (`<profil>/data/<id>/`) ; ajout : images (colors) | Acceptée |
| [0015](0015-rapports-de-resultats.md) | Rapports de résultats des jeux (gazeplayEval) : CSV sans identité, à côté des statistiques | Acceptée |
| [0016](0016-mascotte-bloobloop.md) | BlooBloop, mascotte vectorielle partagée par les jeux (SDK), préférences `MASCOT_*` par profil | Acceptée |
| [0017](0017-chantons-videos-youtube.md) | « Chantons » : vidéos YouTube ouvertes dans le navigateur, désactivé par défaut, consentement par profil | Acceptée (lecture par page locale `nocookie` : décision de l'utilisateur) |

Nouvelle décision : copier le format, numéro suivant, statut « Proposée » tant qu'elle n'est pas validée.
