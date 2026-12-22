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

Le serveur Spring Boot et PostgreSQL peuvent être démarrés avec Docker Compose. Le volume des photos doit être sauvegardé avec la base. Les services push et email fournis dans cette version simulent la livraison. La météo simulée est utilisée par défaut.

## Démarrage local

Depuis la racine, définir POSTGRES_USER, POSTGRES_PASSWORD et éventuellement POSTGRES_DB dans le terminal ou dans le fichier local .env. Puis lancer

~~~powershell
docker compose -f docker-compose.yml -f compose.m4.yml up --build
~~~

L'API est disponible sur le port 8080. Swagger est accessible à /swagger-ui.html. Les migrations Flyway sont incluses dans le JAR lors de la compilation.

Pour activer la météo réelle, fournir le profil Spring weather-live. Pour les alertes automatiques, renseigner également edudrive.weather.area avec la ville de l'école. Le fournisseur choisit le premier résultat du géocodage. Vérifier la ville retenue avant une démonstration.

## Vérifications

~~~powershell
.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=M4*Test' test
Set-Location mobile
flutter pub get
flutter test test/features/m4
~~~

La CI exécute ces vérifications sur les demandes de fusion et les branches prévues. Une recette avec PostgreSQL, les comptes de démonstration et les autres modules reste nécessaire avant livraison.
