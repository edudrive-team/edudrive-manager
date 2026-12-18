# Architecture M4 — socle

Les règles de flotte vivent dans `fleet/application` et les entités JPA restent dans `fleet/infrastructure`. Les migrations M4 sont ajoutées au dossier commun `database/migrations/`; Maven les copie dans l'artefact au chemin Flyway sans créer une deuxième source SQL.

Les pannes sont enregistrées et l'indisponibilité publiée via une boîte d'événements transactionnelle. Les adaptateurs de notification et de météo sont simulés en local. Les tentatives push/email sont persistées et reprises par planificateur. Les documents et photos restent dans un stockage local persistant en développement, remplaçable par un stockage privé.

Le contrôle `FleetEligibility` porte sur l'état mécanique, l'assurance, le contrôle technique, les incidents et la maintenance. Il ne lit pas l'occupation horaire, qui appartient au module M2.

Docker Compose démarre PostgreSQL puis l'API après le contrôle de santé de la base. Spring Actuator fournit les sondes de santé et les métriques Prometheus. GitHub Actions exécute la vérification Maven et l'analyse Flutter à chaque PR.
