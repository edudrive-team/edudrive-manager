# EduDrive Manager

<<<<<<< HEAD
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

=======
Plateforme de gestion d'auto-école et de suivi de conduite : une application Flutter/Dart, une API REST Java/Spring Boot en monolithe modulaire et une base PostgreSQL.

- Backend : Spring Boot + PostgreSQL (`backend/`)
- Mobile : Flutter & Dart (`mobile/`)
- Docs : UML, architecture et API (`docs/`)
- Base : migrations et jeux de données (`database/`)

Répartition du travail : voir [REPARTITION.md](REPARTITION.md), à la racine du dépôt.

## Équipe
>>>>>>> origin/main
- Membre 1 : Bouazzaoui Salma — authentification, comptes, administration et forfaits.
- Membre 2 : Haitam Belarche — réservation, affectations et planification.
- Membre 3 : Anas Benabbou — suivi pédagogique et examens.
- Membre 4 : Anas Charbil — flotte, notifications, supervision et intégration.

<<<<<<< HEAD
Voir [REPARTITION.md](REPARTITION.md) pour les frontières et dépendances des domaines.
=======
Chaque membre développe le back-end, le mobile, les migrations, les tests et la documentation de son domaine. Les profils élève, moniteur, secrétaire et administrateur utilisent ces domaines ; ils ne constituent pas des modules distincts.

## Structure retenue

- `backend/src/main/java/com/edudrive/` : modules métier avec couches web, application, domaine et infrastructure. `common/` est partagé et `security/` appartient à M1.
- `backend/src/main/resources/` : futures ressources de l'API.
- `backend/src/test/java/com/edudrive/` : tests par module.
- `mobile/lib/features/` : fonctionnalités par domaine, avec présentation, domaine et données.
- `mobile/lib/core/` : réseau, configuration, navigation, thème, erreurs, widgets et traductions.
- `mobile/test/features/` : tests par fonctionnalité.
- `database/migrations/` : emplacement unique des futures migrations.
- `database/fixtures/` : futurs jeux de données.
- `docs/uml/`, `docs/architecture/`, `docs/api/` : documentation de conception et d'API.
- `postman/` : futures collections.
- `.github/workflows/` : emplacement réservé aux futurs workflows.

Les dossiers sans contenu sont suivis dans Git grâce aux fichiers `.gitkeep`.
---

## Méthode de travail avec Git

### Règles
1. **Personne ne travaille ni ne pousse directement sur `main`.**
2. `main` est stable et `develop` sert à l'intégration ; chaque fonctionnalité utilise une branche courte créée depuis `develop`.
3. Chaque membre travaille dans ses domaines ; les modifications des dossiers communs nécessitent coordination et revue.
4. On fait un **commit petit et fréquent** (au moins un par jour de travail).
5. Le travail arrive dans `develop` par **Pull Request**, relue par un autre membre ; la livraison vers `main` passe par une PR après recette.

### Étape 1 : récupérer le projet (une seule fois)
1. Accepter l'invitation GitHub reçue par email.
2. VS Code → `Ctrl+Shift+P` → **Git: Clone** → coller l'URL du dépôt → choisir un dossier.
3. Ouvrir le dossier cloné dans VS Code.

### Étape 2 : créer sa branche (une seule fois)
1. Une fois `develop` créée lors de l'initialisation technique, la sélectionner dans VS Code et récupérer sa dernière version.
2. Choisir **Create new branch...**
3. Créer une branche courte avec le préfixe de son domaine : `feature/auth-admin-*` (M1), `feature/planning-*` (M2), `feature/pedagogy-*` (M3) ou `feature/fleet-*` (M4). Utiliser `fix/*` pour une correction.
4. Vérifier que le nom de la branche en bas à gauche a changé.

### Étape 3 : travailler et enregistrer (chaque jour)
1. Écrire le code dans **ses dossiers uniquement**.
2. Sauvegarder les fichiers (**File → Save All**).
3. Ouvrir **Source Control** (icône à gauche).
4. Cliquer sur **+** à côté de *Changes* pour sélectionner les fichiers.
5. Écrire un message clair, par exemple `feat: ajout de la réservation de leçon`.
6. Cliquer sur **Commit**.
7. Cliquer sur **Publish Branch** (la première fois) puis **Sync Changes** (les fois suivantes).

Messages de commit :
- `feat: ...` : nouvelle fonctionnalité
- `fix: ...` : correction d'un bug
- `docs: ...` : documentation
- `chore: ...` : organisation, configuration
- `test: ...` : tests
- `refactor: ...` : réorganisation sans changement fonctionnel

### Étape 4 : récupérer le travail des autres (chaque matin)
1. Passer sur `develop` (nom de la branche en bas à gauche → `develop`).
2. Cliquer sur **Sync Changes** pour récupérer les nouveautés.
3. Revenir sur sa branche.
4. `Ctrl+Shift+P` → **Git: Merge Branch...** → choisir `develop`.
5. S'il y a un conflit, examiner les deux versions avec le propriétaire concerné, préserver les changements utiles, puis vérifier le résultat avant le commit.

### Étape 5 : intégrer une fonctionnalité puis préparer la livraison
1. Sur GitHub, ouvrir l'onglet **Pull requests** → **New pull request**.
2. Choisir : base `develop`, compare `sa branche`.
3. Écrire un titre et une courte description de ce qui a été fait.
4. Demander à un autre membre de relire (**Reviewers**).
5. Après validation, cliquer sur **Merge pull request**.
6. Tous les membres récupèrent ensuite `develop` (étape 4).
7. Après recette intégrée, ouvrir une PR de livraison de `develop` vers `main`, avec revue et vérifications.

### Ce qu'il ne faut JAMAIS faire
- Pousser directement sur `main`.
- Modifier les dossiers d'un autre membre sans le prévenir.
- Envoyer des mots de passe, clés ou fichiers `.env` (ils sont dans `.gitignore`).
- Faire un commit énorme avec toute la semaine de travail.

### En cas de problème
- Ne pas supprimer le dossier ni recloner : demander de l'aide au groupe.
- Copier le message d'erreur complet avant de demander.

---

## Ordre de démarrage
Le socle back-end commun est initialisé dans `backend/` ; son utilisation est décrite ci-dessous. Flutter, les fonctionnalités métier et la CI/CD restent à initialiser lors des étapes correspondantes.

1. Tous : valider les contrats communs, les diagrammes UML, le modèle de données et les décisions ouvertes de [REPARTITION.md](REPARTITION.md).
2. Lors d'une prochaine étape autorisée, M4 coordonne le socle back-end et l'environnement ; M3 coordonne le socle mobile. Chaque membre contribue aux contrats et aux vérifications de son domaine.
3. Après préparation de `develop`, chacun commence une fonctionnalité de son domaine sur une branche courte.

## Démarrer le socle back-end commun

Versions retenues : Java 17, Spring Boot 3.5.16, Maven 3.9.16 via le Wrapper, PostgreSQL 17.12 et Springdoc 2.8.17. Maven gère les versions de JPA, du pilote PostgreSQL et de Flyway via Spring Boot. Aucun Maven système n'est requis.

Depuis la racine du dépôt, dans **PowerShell**, sélectionner un JDK 17 installé et fournir les variables au processus courant. Adapter le chemin du JDK et choisir un mot de passe local :

```powershell
$env:JAVA_HOME = 'C:\Users\USER\.jdks\temurin-17.0.21.1'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
java -version
javac -version
.\backend\mvnw.cmd -version

$env:POSTGRES_DB = 'edudrive'
$env:POSTGRES_USER = 'edudrive'
$env:POSTGRES_PASSWORD = 'remplacer-par-un-mot-de-passe-local'
$env:POSTGRES_PORT = '5432'
```

Ces variables ne modifient pas la configuration système. Docker Compose et le processus Java lancé depuis ce terminal les reçoivent. `.env.example` contient seulement des exemples : un éventuel fichier `.env` doit rester local et est ignoré par Git. **Compose peut lire `.env`, mais Spring Boot ne le charge pas automatiquement** ; pour Java, fournir les mêmes identifiants dans les variables PowerShell. Un changement du mot de passe dans les variables ne modifie pas celui d'une base déjà initialisée.

Si un fichier `.env` local contient déjà les identifiants utilisés pour créer la base, charger ses quatre valeurs dans le terminal au lieu de saisir d'autres identifiants :

```powershell
Get-Content .env | ForEach-Object {
    if ($_ -match '^(POSTGRES_DB|POSTGRES_USER|POSTGRES_PASSWORD|POSTGRES_PORT)=(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1], $matches[2], 'Process')
    }
}
```

Démarrer le moteur Docker Desktop, puis PostgreSQL, les tests et le back-end :

```powershell
docker compose up -d --wait postgres
docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "SELECT 1;"'

Set-Location backend
.\mvnw.cmd verify
.\mvnw.cmd spring-boot:run
```

Les tests nécessitent un PostgreSQL accessible avec les variables indiquées. Ils démarrent le contexte complet sur un port HTTP aléatoire, vérifient la connexion PostgreSQL, Flyway, OpenAPI et Swagger ; ils ne remplacent pas la base par H2. Utiliser une base dédiée aux tests dès que des données métier sont introduites : `DB_URL` peut remplacer l'URL JDBC pour viser cette base existante. Sur Linux/macOS, utiliser `sh ./mvnw` au lieu de `mvnw.cmd`, avec les mêmes variables exportées dans le terminal.

Pour lancer le JAR construit par `verify`, arrêter le précédent processus avec `Ctrl+C`, puis exécuter depuis `backend/` :

```powershell
java -jar target/backend-0.0.1-SNAPSHOT.jar
```

Accès après démarrage : [Swagger UI](http://localhost:8080/swagger-ui/index.html) et [OpenAPI JSON](http://localhost:8080/v3/api-docs). Aucun endpoint métier n'est créé. Le port PostgreSQL est lié à `127.0.0.1` ; si 5432 est occupé, choisir un port libre dans `POSTGRES_PORT` avant de démarrer Compose et Java.

### Ajouter une migration

Écrire chaque migration **uniquement dans `database/migrations/`**, sous le nom `VYYYYMMDDHHMMSS_N__description.sql`, par exemple `V20261214143000_2__creation_lecons.sql`. Utiliser un horodatage UTC et le numéro du membre `N` (1 à 4, ou 0 pour le socle commun) : deux membres travaillant à la même seconde obtiennent ainsi des versions distinctes. Avant fusion, vérifier l'unicité et l'ordre des versions avec l'équipe. Conserver les versions déjà appliquées : toute correction passe par une nouvelle migration.

Maven inclut ces fichiers sous `db/migration` dans le classpath et dans le JAR ; ne pas les copier dans `backend/src/main/resources/`. Flyway les applique au démarrage. Hibernate utilise `ddl-auto=validate` : il vérifie les futures entités sans créer ni modifier les tables. Aucune migration ni table métier n'est fournie à cette étape ; Flyway peut créer sa table technique d'historique.

Pour arrêter PostgreSQL, exécuter `docker compose stop postgres` depuis la racine. Le volume conserve les données ; ne pas utiliser `docker compose down -v` pour un arrêt normal.
>>>>>>> origin/main
