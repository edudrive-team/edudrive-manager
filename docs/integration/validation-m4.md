# Recette fonctionnelle M4

Base intégrée `develop` au commit `a9dfc29169a7c3049919bed27157304cc52c08dd`. Cette recette couvre les exigences M4 du cahier des charges.

| Exigence | État constaté |
| --- | --- |
| 3.1.6 · Rappels à 8 h et 1 h | Planification présente. Test PostgreSQL des insertions concurrentes et des changements de version réussi. |
| 3.1.6 · Notifications et préférences | Historique et préférences présents. Courriel SMTP ajouté, avec essai de livraison sur serveur local. Push encore simulé. |
| 3.1.6 · Modifications et annulations | Relais des événements de réservation présent. Recette complète avec appareils mobiles encore nécessaire. |
| 3.1.6 et 3.5.8 · Position et urgence | Position ponctuelle récupérable à la demande dans le formulaire d’urgence. Le partage continu d’approche reste à réaliser. |
| 3.1.7 · Feedback | Notes et signalements enregistrés. Le type REPORT transmet le signalement au secrétariat et conserve son état de traitement. Recette complète du parcours mobile à effectuer. |
| 3.4.3 et 3.5.5 · Flotte | Fiches, incidents, réparations, assurances, contrôles et entretiens présents. Tests de politique d’entretien réussis. Alertes de seuil et d’échéance présentes. |
| 3.4.4 · Rapports | Exports PDF, CSV et XLSX présents. Test des formats et de la période réussi. |
| 3.4.5 · Tableau de bord | Carte des débuts de leçon par jour et heure ajoutée. Synthèse actuelle de maîtrise, compétences à renforcer et réussite aux examens blancs via M3. La durée moyenne de formation et la réussite aux examens pratiques restent à raccorder. La disponibilité utilise les minutes calendaires. |
| 3.5.8 · Météo | Adaptateur Open-Meteo testé en direct pour Casablanca. Les alertes sont activées lorsque la ville est configurée. Le texte propose un report sans pénalité. |
| Messagerie interne | Test unitaire de création du message et de notification du destinataire réussi. |
| Profils | Vérification des droits par profil non effectuée dans cette recette. |

## Configuration de la recette

Pour les courriels, définir `NOTIFICATIONS_EMAIL=smtp` et renseigner les paramètres SMTP existants ainsi que `MAIL_FROM`. Sans cette option, le canal reste simulé. Le test local ne valide pas la délivrabilité d’un serveur de production.

Pour la météo, activer le profil Spring `weather-live` et définir `WEATHER_AREA` avec la ville de l’école. L’essai réseau facultatif se lance avec `EDUDRIVE_TEST_WEATHER_LIVE=true` et le test Maven `OpenMeteoLiveTest`. La disponibilité dépend du service externe.

## Limites de la validation

Les tests ciblés couvrent les rappels, la politique de flotte, les calculs et formats de rapports, la messagerie, SMTP local et l’adaptateur météo réel. Ils ne constituent pas une recette complète de l’application mobile ni de tous les parcours intégrés. Le choix du fournisseur push et l’enregistrement des appareils restent nécessaires.

Le diagramme de déploiement est disponible dans `docs/uml/deploiement-edudrive.puml`. Le workflow manuel de livraison prépare les artefacts. Le déploiement sur un environnement réel reste à valider avec l’équipe.
