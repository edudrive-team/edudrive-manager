# EduDrive Manager

Plateforme de gestion d'auto-école : application Flutter, API Spring Boot modulaire et PostgreSQL.

## Contribution M4 intégrée

Le travail suit la fiche Membre 4 du guide de coordination, page 13. Le **socle** livré couvre le parc et son état, les relevés, incidents et photos, assurances, entretiens, contrôles techniques, blocage d'aptitude, notifications et rappels H-8/H-1, Docker, CI et supervision initiale. Le complément communication ajoute les conversations dossier/leçon, le feedback noté, les alertes et le port météo simulé.

La géolocalisation d'approche, la heatmap, les indicateurs pédagogiques avancés et les exports PDF/XLSX restent dans les compléments à raccorder. Aucune position GPS n'est enregistrée avant validation collective du consentement, des destinataires et de la conservation. `WeatherPort` utilise un adaptateur simulé et n'appelle pas de service externe.

## Démarrage local

1. Copier `.env.example` vers `.env` et remplacer `POSTGRES_PASSWORD` par un mot de passe local.
2. À la racine du dépôt, lancer `docker compose up --build`.
3. L'API est disponible sur `http://localhost:8080`; son état est visible sur `/actuator/health` et ses métriques Prometheus sur `/actuator/prometheus`.
4. Le ZIP initial ne contenait pas de projet Android/iOS natif. Dans `mobile/`, générer l'hôte Android avec `flutter create --project-name edudrive_mobile --platforms=android .`, puis lancer `flutter pub get` et `flutter run --dart-define=EDUDRIVE_API_URL=http://10.0.2.2:8080`. Remplacer l'adresse selon le simulateur ou l'appareil utilisé. Le sélecteur photo demande Dart 3.11 ou plus récent.

Flyway applique le SQL canonique conservé sous `database/migrations/`. Les photos sont stockées dans le volume Docker `fleet_photos`, hors du répertoire web.

## API M4

- Flotte : `/api/fleet/vehicles`, relevés `/readings`, incidents `/incidents`, photos `/photos`, entretien, réparations, assurances et contrôles techniques.
- Aptitude destinée à M2 : `GET /api/fleet/vehicles/{id}/eligibility?onDate=YYYY-MM-DD`. L'occupation horaire reste la propriété de M2.
- Notifications : `/api/notifications` et `/api/notifications/preferences`.
- Communication : `/api/communication/conversations`, `/feedback`, `/alerts` et `/weather`.
- Vue de supervision : `/api/dashboard/fleet`; rapport CSV de flotte : `/api/dashboard/fleet.csv`.
- Contrats internes M2/M3, ordre transactionnel, hypothèses et limites : [docs/api/member4.md](docs/api/member4.md).

Les canaux push/email sont simulés et remplaçables via `NotificationChannelProvider`. Le CI vérifie le backend Maven et analyse le client Flutter.

## Équipe

- Membre 1 : Bouazzaoui Salma — authentification, comptes, administration et forfaits.
- Membre 2 : Haitam Belarche — réservation, affectations et planification.
- Membre 3 : Anas Benabbou — suivi pédagogique et examens.
- Membre 4 : Anas Charbil — flotte, notifications, supervision et intégration.

Voir [REPARTITION.md](REPARTITION.md) pour les frontières et dépendances des domaines.
