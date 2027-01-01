# Cartographie de la navigation Flutter

Base de départ : develop intégré à 90eeaa5. L'audit porte sur le manifeste Flutter, main.dart, planning_app.dart, les routes M1/M2, les écrans, les dépôts clients et les droits du serveur. Les sections 3.1 à 3.5 et 4 du cahier des charges servent de référence.

| Fonction | Accès avant | Destination après |
|---|---|---|
| Connexion, inscription, activation, réinitialisation, second facteur | Écrans M1 indépendants | Même parcours M1 avec un cadre visuel commun |
| Forfait et mouvements personnels | Tiroir / Mon forfait | Accueil ou Profil / Mon forfait / Historique |
| Réserver, consulter et modifier une leçon | Accueil, pied et tiroir en doublon | Planning / Réserver ou Mes leçons / détail |
| Calendrier, disponibilité, congés, arbitrage, export | Tiroir uniforme et calendriers séparés | Planning / calendrier et actions du rôle |
| Attente, flash et sessions pratiques | Tiroir uniforme | Planning / Réservation et examens |
| Déroulement, QR, consentement, trace, clôture et évaluation | Mes séances dans le tiroir, détail M2 | Séances du moniteur ou Apprendre / Séances de l'élève |
| Livret, graphiques, PDF, résultats, blancs, préparation et badges | Entrées M3 dispersées | Apprendre |
| Notes et suivi des élèves | Écrans M3 accessibles par séance | Élèves du moniteur / suivi de séance, accès serveur conservé |
| Dossiers, recherche, inscription, documents | Tiroir / Élèves puis fiche | Dossiers / recherche ou inscription puis fiche |
| Attribution, ajustement, prolongation | Fiche élève / forfait | Forfaits / écran intégré de suivi et de gestion |
| Personnel, offres, rôles et permissions, paramètres | Écrans M1 intégrés à `develop` pendant la refonte | Comptes ou Gestion selon le droit M1 |
| Saisie d’un résultat d’examen pratique | Écran M3 intégré à `develop` pendant la refonte | Gestion / Résultat d’examen pratique pour les profils autorisés |
| Notifications et échanges | Espace de gestion, ouvert sur un tableau de bord interdit à l'élève | Messages ou cloche / onglets dédiés |
| Feedback, alertes et météo | Commandes M4 génériques | Communications, avec actions filtrées selon le rôle |
| Tableau de bord, flotte, rapports et audit | Espace de gestion / onglets et tiroir | Pilotage, Flotte, Rapports, Gestion / Audit |
| Langue et déconnexion | Tiroir commun | Langue dans l'en-tête et actions de profil |
| Types de leçons | Entrée générale M2 | Gestion / Types de leçons pour les rôles autorisés |

Les chemins M1 et M2 historiques restent reconnus. Les onglets sont des espaces de présentation, les services existants restent responsables des autorisations et des transactions. Les modules ne sont pas fusionnés dans un nouveau dépôt de données.
