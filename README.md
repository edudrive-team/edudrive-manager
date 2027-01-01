# EduDrive Manager

Plateforme de gestion d'auto-école et de suivi de conduite : une application Flutter/Dart, une API REST Java/Spring Boot en monolithe modulaire et une base PostgreSQL.

- Backend : Spring Boot + PostgreSQL (`backend/`)
- Mobile : Flutter & Dart (`mobile/`)
- Docs : UML, architecture et API (`docs/`)
- Base : migrations et jeux de données (`database/`)

Répartition du travail : voir [REPARTITION.md](REPARTITION.md), à la racine du dépôt.

## Équipe
- Membre 1 : Bouazzaoui Salma — authentification, comptes, administration et forfaits.
- Membre 2 : Haitam Belarche — réservation, affectations et planification.
- Membre 3 : Anas Benabbou — suivi pédagogique et examens.
- Membre 4 : Anas Charbil — flotte, notifications, supervision et intégration.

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

## Droits par rôle M1

Les droits d'administration (`STUDENT_MANAGE`, `PACKAGE_ADJUST`, `AUDIT_READ`…) sont accordés aux rôles dans la table `role_permissions` et vérifiés par `SecurityConfig` à chaque requête. L'administrateur les modifie dans l'écran « Droits par rôle » (`/admin/roles`) ; il garde toujours `STAFF_MANAGE` et `SETTINGS_EDIT`, et chaque changement est tracé dans le journal d'audit. Ces droits couvrent les routes `/api/v1/admin/**` ; les modules M2, M3 et M4 raisonnent toujours par rôle.

## Emails et relances M1

### Voir les emails en développement

Mailpit reçoit tous les emails sans les transmettre à personne. Depuis la racine, avec les variables PostgreSQL ci-dessus :

```powershell
docker compose up -d --wait postgres
docker compose up -d mailpit

Set-Location backend
$env:SPRING_PROFILES_ACTIVE = 'dev'
.\mvnw.cmd spring-boot:run
```

Les emails apparaissent sur [http://localhost:8025](http://localhost:8025) : activation du compte (code, et lien à usage unique qui demande le mot de passe choisi à l'inscription, valable aussi longtemps que le code ; la page permet aussi d'annuler une inscription qu'on n'a pas faite), invitation d'un compte créé par l'école, confirmation d'un nouvel email et avertissement à l'ancien, réinitialisation du mot de passe, connexion du personnel hors horaires (envoyée aux administrateurs). Le nom de l'école vient de la configuration de l'auto-école.

### Vérification des contacts

- **Compte créé par l'école** (élève au guichet, personnel) : il reste en attente. La personne reçoit un lien à usage unique, valable 7 jours (`edudrive.security.code.invitation-ttl`), pour choisir son mot de passe, ce qui active le compte. L'invitation se renvoie depuis la fiche ; le lien précédent ne fonctionne alors plus. Un administrateur ne peut pas activer à la main un compte jamais vérifié.
- **Email et téléphone donnés ensemble** : l'invitation part par email, le téléphone reste à confirmer.
- **Changement d'email ou de téléphone** (profil ou secrétariat) : la nouvelle valeur reste en attente jusqu'à la saisie du code envoyé au nouveau contact, par la personne dans son profil ou par le secrétariat au guichet. D'ici là, l'ancien contact sert à la connexion et aux envois. L'ancien email est ensuite prévenu.
- **Identité redemandée dans le profil** : changer ou retirer un contact exige le mot de passe actuel, avec le même compteur d'essais et le même blocage que la connexion. Un compte ouvert avec Google, sans mot de passe choisi, présente à la place une connexion Google de moins de 5 minutes. Au secrétariat, aucun mot de passe : la pièce d'identité fait foi et l'action est auditée au nom de son auteur. Un membre du personnel change ses propres contacts depuis son profil seulement.

### Limites d'essais

| Secret saisi | Limite |
| --- | --- |
| Mot de passe (connexion, lien d'activation, profil, changement de mot de passe), code TOTP, code de secours | Compteur commun au compte : 5 échecs, puis blocage de 15 minutes (`edudrive.security.login`). |
| Code reçu (activation, mot de passe oublié, confirmation d'un contact) | 5 essais par code, un envoi par minute, 10 par jour (`edudrive.security.code`). |
| Lien d'invitation | Aucun essai à compter : jeton aléatoire de 256 bits, à usage unique. |

Tout nouvel endpoint M1 qui accepte un mot de passe ou un code doit être limité puis déclaré dans `SecretEndpointsTests`.

### Choisir l'envoi des codes

| `CODE_DELIVERY` | Effet |
| --- | --- |
| vide (défaut) | Inscription, création de compte, changement de contact et mot de passe oublié répondent 503 : aucun code ne peut partir. |
| `log` | Codes écrits dans les journaux, pour une démonstration sans Mailpit. |
| `smtp` | Emails réels. Le profil `dev` choisit `smtp` vers Mailpit, le profil `gmail` vers Gmail. |

Avec `smtp` : `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_AUTH`, `SMTP_STARTTLS` et `MAIL_FROM`. `PUBLIC_URL` est l'adresse de l'API écrite dans les liens d'activation et d'invitation : sur un vrai téléphone, `http://localhost:8080` ne fonctionne pas, mettre l'adresse du PC sur le réseau.

**Le téléphone est simulé.** Aucun SMS n'est envoyé : pour un compte identifié par son numéro, le code est écrit dans les journaux, **même avec `smtp`**. Ne pas ouvrir l'inscription par téléphone en production sans fournisseur de SMS.

### Emails réels (Gmail)

Le profil `gmail` envoie de vrais emails par `smtp.gmail.com:587`, toujours chiffrés (STARTTLS obligatoire).

1. **Créer un mot de passe d'application Google.** Sur le compte Gmail de l'école, activer la validation en deux étapes, puis ouvrir [Mots de passe des applications](https://myaccount.google.com/apppasswords) et en créer un pour « EduDrive ». Google affiche 16 lettres, une seule fois. Le mot de passe habituel du compte ne fonctionne pas.
2. **Remplir `.env`** à la racine, d'après `.env.example`. Ce fichier reste local : ne jamais l'envoyer sur Git.

   | Variable | Valeur |
   | --- | --- |
   | `SMTP_USERNAME` | L'adresse Gmail. |
   | `SMTP_PASSWORD` | Le mot de passe d'application, **sans les espaces**. |
   | `MAIL_FROM` | La même adresse : Gmail remplace un expéditeur qui n'est pas un alias du compte. |
   | `PUBLIC_URL` | L'adresse du PC sur le réseau, par exemple `http://192.168.1.10:8080`, pour que les liens s'ouvrent sur un téléphone. |

   Le script lit `.env` comme du Bash : entourer d'apostrophes une valeur qui contient un espace, `$`, `&` ou `#`.
3. **Démarrer**, PostgreSQL étant lancé et le JDK 17 sélectionné, depuis la racine dans un terminal **Git Bash** (dans PowerShell, `bash` peut ouvrir WSL) :

   ```bash
   bash scripts/start-backend.sh gmail
   ```

   Sans argument, le script choisit le profil `dev` (Mailpit). Il accepte aussi les migrations Flyway arrivées dans le désordre (`SPRING_FLYWAY_OUT_OF_ORDER=true`).

**Limite : environ 500 emails par jour** pour un compte Gmail gratuit ; au-delà, Google bloque les envois pendant un jour environ. Cela suffit pour une démonstration, pas pour une vraie école.

**Email non reçu ?** Vérifier d'abord les **spams**. Sinon, chercher « non envoyé » dans les journaux de l'API : `MailAuthenticationException` indique un mauvais `SMTP_USERNAME` ou `SMTP_PASSWORD`.

### Relances automatiques des élèves

Chaque jour à 9 h (heure de l'école), M1 relance les élèves dont le forfait est faible, épuisé ou proche de l'expiration, ou dont une pièce manque ou expire bientôt. Les seuils et le calendrier (`reminderDays`, par défaut J, J+3 et J+7) se règlent dans la configuration de l'auto-école ; un calendrier vide arrête les relances. `STUDENT_REMINDER_CRON` change l'heure, `-` désactive la tâche.

La première relance est prévue en push et les suivantes par email, mais le service de notification de M4 ne permet pas encore de choisir le canal : chaque relance part sur tous les canaux acceptés par l'élève, et les fournisseurs push et email de M4 sont simulés (journaux). Ces relances n'apparaissent donc pas dans Mailpit.

## Configurer Google OAuth

Le bouton « Continuer avec Google » (M1) demande à Google un jeton d'identité ; l'API le vérifie, puis ouvre la session EduDrive habituelle.

Google exige **deux** clients OAuth dans le **même** projet de la [console Google Cloud](https://console.cloud.google.com/), section « Google Auth Platform » :

| Client | État | Où il sert |
| --- | --- | --- |
| Web | Déjà créé : `428672049157-pq74161vop4faho3l27hgvhdq9qr7466.apps.googleusercontent.com` | API (destinataire exigé du jeton) et application (`GOOGLE_SERVER_CLIENT_ID`) |
| Android | **À créer par la personne qui compile l'APK** | Google reconnaît l'application installée ; son ID n'est reporté nulle part |

L'ID client est public. Le code secret du client Web n'est pas utilisé : ne jamais l'ajouter au dépôt.

### 1. Créer le client Android (personne qui compile l'APK)

Un APK de debug est signé par la clé de debug **du poste qui le compile** : chaque poste a sa propre empreinte SHA-1, donc son propre client Android. Lire l'empreinte (`keytool` est fourni avec le JDK) :

```powershell
keytool -list -v -alias androiddebugkey -keystore "$env:USERPROFILE\.android\debug.keystore" -storepass android -keypass android
```

Si le fichier n'existe pas, le premier build Android le crée. Puis, dans « Google Auth Platform > Clients > Créer un client », choisir le type **Android** :

- nom du package : `com.edudrive.edudrive_mobile` ;
- empreinte du certificat SHA-1 : la valeur après `SHA1:` dans le résultat de la commande.

Il faut avoir accès au projet Google Cloud ; sinon, transmettre l'empreinte à la personne qui le gère. Un APK signé avec une autre clé demande un autre client Android.

### 2. Déclarer les utilisateurs test

Tant que l'application est en mode test, **seuls les comptes Google déclarés dans « Google Auth Platform > Audience > Utilisateurs test » peuvent se connecter** ; Google refuse les autres. Y ajouter chaque compte utilisé pendant la démonstration.

### 3. Lancer l'API

L'ID client Web est déjà dans `application.properties` (`edudrive.security.oauth.google.client-id`) : rien à définir. Pour utiliser un autre projet Google :

```powershell
# Terminal de l'API, avant le démarrage
$env:EDUDRIVE_SECURITY_OAUTH_GOOGLE_CLIENT_ID = '<autre-id-client-web>.apps.googleusercontent.com'
```

### 4. Compiler l'application

Depuis `mobile/`. Sur un téléphone, remplacer `192.168.1.10` par l'adresse du PC sur le réseau :

```powershell
flutter build apk --debug --dart-define=EDUDRIVE_API_URL=http://192.168.1.10:8080 --dart-define=GOOGLE_SERVER_CLIENT_ID=428672049157-pq74161vop4faho3l27hgvhdq9qr7466.apps.googleusercontent.com
```

L'APK est dans `build/app/outputs/flutter-apk/app-debug.apk`. Sur l'émulateur :

```powershell
flutter run --dart-define=EDUDRIVE_API_URL=http://10.0.2.2:8080 --dart-define=GOOGLE_SERVER_CLIENT_ID=428672049157-pq74161vop4faho3l27hgvhdq9qr7466.apps.googleusercontent.com
```

L'APK est en mode debug : la signature de livraison n'est pas encore configurée, et une version release exige une API en HTTPS. Sans `GOOGLE_SERVER_CLIENT_ID`, le bouton est masqué ; il l'est aussi hors d'Android. L'appareil doit avoir les services Google Play et un compte Google ajouté.

### Règles de connexion

| Situation | Résultat |
| --- | --- |
| Compte actif avec le même email | Session ouverte ; le compte Google est lié au compte EduDrive. |
| Administrateur | Code TOTP toujours demandé. |
| Aucun compte | Compte élève actif, catégorie provisoire B (ou la première proposée), à choisir dans « Mon profil ». |
| Inscription jamais activée | Compte activé ; l'ancien mot de passe ne fonctionne plus. |
| Compte désactivé, verrouillé ou bloqué après trop d'échecs | Refus. |
| Email non vérifié par Google, ou compte déjà lié à un autre compte Google | Refus. |

Un compte créé avec Google n'a pas de mot de passe connu : « Mot de passe oublié » permet d'en choisir un.

### En cas d'échec

| Symptôme | Cause probable |
| --- | --- |
| « Connexion avec Google annulée » sans avoir annulé | Empreinte SHA-1 ou nom de package différent du client Android, ou ID Android fourni à la place de l'ID Web. Le détail est dans `flutter logs`. |
| `INVALID_OAUTH_TOKEN` (401) | ID client Web différent entre l'API et `GOOGLE_SERVER_CLIENT_ID`, ou horloge du serveur décalée. |
| `OAUTH_NOT_CONFIGURED` (503) | ID client vide dans la configuration de l'API. |
| Google affiche un accès bloqué ou refusé | Compte absent des utilisateurs test. |
| `OAUTH_UNAVAILABLE` (503) | L'API ne joint pas `www.googleapis.com` pour lire les clés publiques. |

## Back-end métier M2 : réservation et planification

Le module M2 fournit désormais les leçons, disponibilités, congés, réservations, calendriers et arbitrages. Les contrats M1/M4, les hypothèses, les endpoints et la collection Postman sont décrits dans [la documentation planning-core](docs/api/planning-core.md).

Les tests métier utilisent une base PostgreSQL distincte `edudrive_test`. Avant `mvnw.cmd verify`, définir `DB_URL` vers cette base comme indiqué dans cette documentation. Les fournisseurs métier et l’authentification M1/M4 restent à raccorder : sans eux, le serveur démarre mais refuse explicitement les opérations concernées en HTTP 503.

## Back-end avancé M2

Suggestions explicables, replanification assistée, liste d’attente, cohortes flash, WebSocket privé, export ICS et sessions pratiques sont décrits dans [planning-advanced](docs/api/planning-advanced.md). Cette documentation précise les API, les migrations, les réglages et les contrats M1/M3/M4. La [collection Postman avancée](postman/planning-advanced.postman_collection.json) complète celle du socle.

## Application Flutter M2

Le socle mobile de M4 est réutilisé avec les fonctionnalités de réservation et de planification M2. Voir [la documentation mobile](docs/mobile/planning-mobile.md) pour les écrans, les contrats M1/M3/M4, les commandes et les limites des API. Les [résultats de validation](docs/mobile/planning-mobile-validation.md) distinguent les interfaces simulées des appels réels au serveur. L’intégration de planning-advanced dans develop reste nécessaire pour la recette avancée.
