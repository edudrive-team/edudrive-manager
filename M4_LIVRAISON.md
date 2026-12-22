# Livraison du membre 4

La version intégrée reprend l'archive develop fournie et ajoute les modules M4. L'archive des modifications contient les fichiers à copier à la racine du dépôt, en conservant leurs chemins. Elle inclut deux points de raccordement Flutter dans main.dart et planning_app.dart. Faire relire ces changements communs par l'équipe avant fusion.

## Contenu

- Flotte, relevés, incidents avec photos, entretiens, réparations, assurances et contrôles techniques.
- Vérification d'aptitude des véhicules pour M2 et port de relevés de séance pour M3.
- Centre de notifications, préférences par canal et type, rappels, alertes de flotte et de météo.
- Messagerie liée aux dossiers ou leçons, feedback, annonces et alertes d'urgence.
- Tableau de bord par période et exports PDF, CSV et XLSX.
- Écrans Flutter accessibles depuis le menu de l'application après ouverture de session.
- Dockerfile, fichier Compose complémentaire, vérifications GitHub Actions et documentation.

## Vérification locale

Consulter docs/architecture/deploiement-m4.md pour démarrer la base et l'API. Les contrats et les limites des indicateurs figurent dans docs/api/m4.md.

Les tests ciblés Java M4 et les deux tests Flutter des repositories ont été exécutés. La compilation Java et l'analyse des fichiers Dart M4 ont été effectuées. L'analyse Dart signale des suggestions de style. La recette avec PostgreSQL et le démarrage des conteneurs restent à vérifier, le moteur Docker étant indisponible sur le poste de préparation.

## Points à valider avec le groupe

- M1 doit raccorder la session réelle au SessionBridge déjà présent dans le projet.
- M3 doit aligner les identifiants et fournir les données d'examens et de compétences nécessaires aux indicateurs pédagogiques.
- Les adaptateurs push et email sont simulés. Les fournisseurs réels restent à choisir.
- La météo réelle nécessite le profil weather-live. Les alertes automatiques nécessitent la ville de l'école.
- Les coordonnées d'urgence peuvent être saisies dans le formulaire. La récupération automatique du GPS mobile reste à raccorder.
- Les taux d'utilisation utilisent les minutes calendaires. Les horaires d'ouverture et les règles de disponibilité sont à valider avec l'équipe.
- Le relais d'incident respecte la fenêtre de 31 jours du contrat M2. Une extension de ce contrat permettrait de couvrir un horizon supérieur.
