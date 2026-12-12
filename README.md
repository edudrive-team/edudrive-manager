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
La livraison actuelle porte sur l'organisation des dossiers et la répartition du travail. Aucun projet Spring Boot ou Flutter exécutable, aucune fonctionnalité métier, migration SQL ou configuration CI/CD n'est encore initialisé.

1. Tous : valider les contrats communs, les diagrammes UML, le modèle de données et les décisions ouvertes de [REPARTITION.md](REPARTITION.md).
2. Lors d'une prochaine étape autorisée, M4 coordonne le socle back-end et l'environnement ; M3 coordonne le socle mobile. Chaque membre contribue aux contrats et aux vérifications de son domaine.
3. Après préparation de `develop`, chacun commence une fonctionnalité de son domaine sur une branche courte.
