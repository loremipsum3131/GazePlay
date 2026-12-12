# BlooBloop — spécification GazePlay Rebond

## Mission
Inspecter le dépôt et ses conventions avant toute modification. Créer un composant de mascotte réutilisable, indépendant des jeux, compatible avec le moteur graphique et le système de regard existants. Ne pas introduire de dépendance sans justification. La planche PNG est une référence artistique, pas un sprite à découper. Les SVG fournis sont une première base vectorielle éditable, à affiner si nécessaire.

## Identité
BlooBloop (deux syllabes : Bloo-Bloop) est un petit monstre rond, légèrement asymétrique, avec trois mèches, deux grands yeux blancs, des pupilles sombres, deux petits bras et deux pieds ovales. Pas de nez, de texture ni de détails inutiles. Silhouette constante, contours arrondis, sourire espiègle. Aucune couleur ne définit son identité.

## Contrat graphique
Repère SVG 256 × 256, fond transparent, marge de sécurité. Calques nommés : feet, arms, body, eyes, pupils, brows, mouth. Séparer les yeux et les membres dans le composant natif pour les animer. Utiliser une palette sémantique : body, outline, eyeWhite, pupil, mouth, tongue. Les fichiers SVG utilisent des couleurs explicites pour rester portables ; remplacer les couleurs par des propriétés de peinture au chargement ou construire les formes natives à partir des tracés. Ne pas supposer que JavaFX SVGPath interprète un document SVG complet : il ne lit que les données de chemin.

## API proposée (à adapter au dépôt)
MascotView : setEmotion(Emotion), setPalette(MascotPalette), lookAt(x,y), play(Animation), setReducedMotion(boolean), reset(), dispose(). Les coordonnées de regard doivent être converties dans le repère local ; borner le déplacement des pupilles dans les yeux. Toutes les modifications de scène sur le thread graphique. Une animation interrompue doit restituer un état cohérent. Libérer écouteurs et animations lors de la fermeture du jeu.

## Expressions
NEUTRAL : sourire fermé, regard centré ; HAPPY : sourire ouvert ; LAUGH : yeux en arcs, bouche grande ouverte ; MISCHIEVOUS : clin d’œil et sourire asymétrique ; SURPRISED : yeux grands ouverts, bouche ronde ; CURIOUS : regard décentré, sourcil levé ; AMAZED : grands yeux, sourire ouvert ; PROUD : yeux fermés, sourire ; ENCOURAGING : sourire et bras levé ; LOVE : cœurs ; SAD : sourcils inclinés et bouche inversée ; SULKY : sourcils froncés ; TIRED : paupières basses et bâillement ; SLEEPING : yeux fermés ; AWAKE : yeux ouverts et bras levés. Les émotions négatives servent aux jeux d'expression, jamais à sanctionner une absence de réponse ou un échec.

## Personnalisation
Proposer des couleurs prédéfinies et un sélecteur libre accessible, avec aperçu. Couleur initiale #FFB800. Palette : #FFB800, #19BBD0, #8BCB20, #F04488, #9254D5, #EF4444, #427BE5. Conserver les yeux lisibles et choisir un contour sombre ou clair selon le fond et la couleur. Prévoir un halo statique optionnel. Sauvegarder la préférence dans le système de configuration existant, par profil si disponible. Ne jamais utiliser uniquement la couleur pour communiquer un état. Les SVG ne constituent pas une validation clinique de contraste.

## Animations
Idle : respiration légère facultative ; blink : clignement naturel occasionnel ; celebrate : un ou deux rebonds doux ; wink : clin d’œil ; wave : rotation du bras ; squash/stretch : déformation modérée ; peek : apparition derrière un objet ; point : orientation du bras et du regard. Paramètres de départ : transitions 200–400 ms, célébration 600–1000 ms, à ajuster après essais. Pas de flash, stroboscope, mouvement permanent imposé ou son automatique. Mode mouvement réduit : pose statique ou transition douce. Ne pas déplacer une cible pendant une fixation en cours.

## Intégration oculaire et accessibilité
Réutiliser les événements et la durée de fixation configurés dans GazePlay Rebond, sans créer un second moteur de gaze tracking. Distinguer survol et activation. Une réaction ne doit pas voler le focus ni masquer l'objectif du jeu. Mascotte désactivable, taille configurable, mode décoratif non interactif. Les sons sont facultatifs. Ne pas interpréter une absence de regard comme une émotion de l'enfant. Tester avec souris et eye tracker, sur fonds clairs/sombres et à différentes tailles, avec les enfants et accompagnants avant généralisation.

## Livraison attendue
1. Audit court du dépôt et proposition des fichiers à modifier.
2. Composant partagé et catalogue des émotions/animations.
3. Écran de démonstration : toutes les émotions, palettes, regard et mouvement réduit.
4. Intégration pilote dans un seul jeu, puis généralisation après validation.
5. Tests de changement de couleur sans perte d'expression, transitions interrompues, limites des pupilles, nettoyage des ressources, persistance des préférences et absence d'interférence avec la fixation.

Ne pas réécrire les jeux existants sans validation. Les noms d'API sont indicatifs : suivre les conventions réelles du projet.

## Contrat des ressources livrées
Les SVG autonomes sont dans svg/emotions et svg/palettes. Les pièces de la pose HAPPY sont dans svg/parts, avec le même viewBox et les coordonnées originales. Les groupes des SVG d'émotion sont la référence pour les variantes du visage. Les attributs data-fill-role et data-stroke-role indiquent les peintures dynamiques ; ne pas remplacer globalement les couleurs hexadécimales. Les fichiers restent affichables sans CSS. Le manifeste JSON décrit les chemins et la palette.

## BlooBloop Studio
Créer un écran de démonstration isolé avec sélection de chaque émotion, palette prédéfinie et couleur libre, aperçu clair/sombre, taille, mouvement réduit, simulation souris et regard réel via le moteur existant. Les boutons doivent être utilisables par fixation, avec durée configurée et retour visuel stable. Ajouter un bouton de retour à la palette initiale. Ne pas modifier tous les jeux avant validation.

## Critères de recette
- Chaque émotion fonctionne avec chaque couleur, sans modifier les yeux ou la langue involontairement.
- Les pupilles restent dans leurs yeux, et les yeux fermés ne montrent pas de pupilles.
- Les animations des membres et du corps sont indépendantes du visage ; pas de fuite de listeners ou de timelines.
- Tester plusieurs tailles, fonds et modes de mouvement ; vérifier les préférences après redémarrage.
- Vérifier les performances sur le matériel cible et documenter les mesures réelles.
- Aucun échec ne déclenche une émotion négative par défaut.
- Présenter les résultats et les limites avant intégration pilote.
