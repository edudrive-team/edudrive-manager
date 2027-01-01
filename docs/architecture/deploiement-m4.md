# Déploiement EduDrive

~~~mermaid
flowchart LR
  Mobile["Application Flutter"] --> API["API Spring Boot"]
  API --> DB[("PostgreSQL")]
  API --> Photos[("Volume des photos de flotte")]
  API --> Weather["Open-Meteo"]
  API --> Delivery["Adaptateurs push et email"]
  CI["GitHub Actions"] --> Build["Compilation et tests"]
~~~

Le serveur Spring Boot et PostgreSQL peuvent être démarrés avec Docker Compose. Le volume des photos doit être sauvegardé avec la base. Le push est simulé par défaut. Le courrier SMTP et la météo réelle peuvent être activés dans l’environnement.

## Démarrage local

Depuis la racine, définir POSTGRES_USER, POSTGRES_PASSWORD et éventuellement POSTGRES_DB dans le terminal ou dans le fichier local .env. Puis lancer

~~~powershell
docker compose -f docker-compose.yml -f compose.m4.yml up --build
~~~

L'API est disponible sur le port 8080. Swagger est accessible à /swagger-ui.html. Les migrations Flyway sont incluses dans le JAR lors de la compilation.

Pour activer la météo réelle, fournir le profil Spring weather-live. Pour les alertes automatiques, renseigner également edudrive.weather.area avec la ville de l'école. Le fournisseur choisit le premier résultat du géocodage. Vérifier la ville retenue avant une démonstration.

Avec Compose, définir `SPRING_PROFILES_ACTIVE=weather-live` et `WEATHER_AREA` dans l’environnement. Pour le courrier, définir `NOTIFICATIONS_EMAIL=smtp` et les paramètres `SMTP_HOST`, `SMTP_PORT` et `MAIL_FROM` adaptés au serveur utilisé. Les autres paramètres SMTP sont transmis par le fichier Compose complémentaire.

## Vérifications

~~~powershell
.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=M4*Test' test
Set-Location mobile
flutter pub get
flutter test test/features/m4
~~~

La CI exécute ces vérifications sur les demandes de fusion et les branches prévues. Une recette avec PostgreSQL, les comptes de démonstration et les autres modules reste nécessaire avant livraison.

Le workflow manuel « Préparer la livraison EduDrive » construit une image API et un APK, puis les joint aux artefacts GitHub Actions. Le déploiement sur un serveur reste à définir avec l’équipe selon l’environnement retenu.
