# EduDrive Manager - Répartition et organisation du projet

## 1. Objet et références

Cette étape crée uniquement l'arborescence du monorepo, ce document et les fichiers `.gitkeep` nécessaires au suivi des dossiers par Git. La racine de travail est le clone `edudrive-equipe/` du dépôt GitHub `edudrive-manager` ; aucun dossier de projet supplémentaire n'est imbriqué.

Références consultées localement :

- **Référence fonctionnelle** : `EduDrive Manager - Cahier des charges.pdf`, 12 pages, trouvé dans les téléchargements. Le fichier demandé avec le suffixe `(2)` n'a pas été trouvé : l'identité de version avec cette référence reste à confirmer.
- **Référence d'organisation** : `EduDrive_Guide_coordination.pdf`, 40 pages, trouvé dans les téléchargements. La copie `EduDrive_Guide_coordination (1).pdf` a un contenu binaire identique.
- **Consignes de cette étape** : elles précisent les sous-dossiers et limitent les créations à `REPARTITION.md` et aux `.gitkeep`.

Le projet vise une seule application Flutter/Dart, une API REST Java/Spring Boot organisée en monolithe modulaire et une base PostgreSQL commune. Chaque domaine conserve la propriété de ses données et de ses règles. Les quatre membres développent chacun une tranche Full Stack ; le découpage ne se fait ni par profil utilisateur ni par couche technique.

Les identifiants M1 à M4 désignent des responsables fonctionnels. Le README conserve la correspondance avec les noms déjà présents dans le dépôt ; les comptes GitHub associés restent à confirmer par l'équipe.

## 2. Propriété des modules

Les chemins back-end du tableau sont relatifs à `backend/src/main/java/com/edudrive/`. Les chemins Flutter sont relatifs à `mobile/lib/features/`.

| Responsable | Périmètre | Modules back-end | Fonctionnalités Flutter |
| --- | --- | --- | --- |
| Membre 1 (M1) | Authentification et administration | `auth/`, `users/`, `administration/`, `packages/`, `security/` | `auth/`, `administration/`, `packages/` |
| Membre 2 (M2) | Réservation et planification | `booking/`, `planning/` | `booking/`, `planning/` |
| Membre 3 (M3) | Suivi pédagogique et examens | `pedagogy/`, `exams/` | `pedagogy/`, `exams/` |
| Membre 4 (M4) | Flotte, supervision et intégration | `fleet/`, `notifications/`, `dashboard/`, `communication/` | `fleet/`, `notifications/`, `dashboard/`, `communication/` |
| Les quatre membres | Socles techniques partagés | `common/` | `mobile/lib/core/` (hors `features/`) |

Les 13 modules back-end attribués individuellement, le dossier partagé `common/` et les 11 fonctionnalités Flutter ont ainsi un responsable identifié. `security/` est technique et appartient à M1 ; `common/` reste sous responsabilité collective.

### Membre 1 - Authentification et administration

**Dossiers back-end :** `auth/`, `users/`, `administration/`, `packages/`, `security/`.

**Dossiers Flutter :** `features/auth/`, `features/administration/`, `features/packages/`.

**Responsabilités :**

- Inscription, activation, authentification et récupération du mot de passe.
- JWT, BCrypt, OTP, OAuth et biométrie.
- RBAC et authentification à deux facteurs, dont TOTP administrateur.
- Gestion des comptes, des profils, des élèves et du personnel.
- Dossiers administratifs et pièces justificatives.
- Gestion et attribution des forfaits.
- Solde, retenue et décompte des heures.
- Historique, prolongations et ajustements motivés des forfaits.
- Configuration de l'auto-école.
- Journal d'audit.
- Export des données personnelles et suppression de compte.

M1 possède les comptes, les dossiers et les forfaits. Il fournit les interfaces publiques d'identité, d'habilitation, de solde, de quota d'examens blancs et d'audit. Il effectue les écritures de forfait sur demande de M2 et ne redéfinit pas les transitions des leçons.

### Membre 2 - Réservation et planification

**Dossiers back-end :** `booking/`, `planning/`.

**Dossiers Flutter :** `features/booking/`, `features/planning/`.

**Responsabilités :**

- Créneaux horaires et types de leçons.
- Réservation, report et annulation.
- Disponibilités et congés des moniteurs.
- Calendriers des utilisateurs.
- Affectation des véhicules et des moniteurs.
- Détection et prévention des doubles réservations.
- Cycle de vie des leçons et gestion des transitions d'état.
- Arbitrage des demandes de modification.
- Application des politiques d'annulation.
- Moteur de planification intelligent.
- Liste d'attente et créneaux flash.
- Export ICS.
- Communication en temps réel du planning.
- Planification des sessions d'examen pratique.

**M2 possède exclusivement la logique métier de réservation, les affectations et les transitions d'état d'une leçon**, y compris démarrage, arrêt et absence. Il utilise les services de forfaits de M1 pour les retenues, libérations et décomptes, et les services de M4 pour l'aptitude des véhicules. L'occupation horaire d'un véhicule appartient à M2 ; son état mécanique appartient à M4.

### Membre 3 - Suivi pédagogique et examens

**Dossiers back-end :** `pedagogy/`, `exams/`.

**Dossiers Flutter :** `features/pedagogy/`, `features/exams/`.

**Responsabilités :**

- Interfaces de démarrage et d'arrêt des séances.
- Vérification de présence par QR Code.
- Suivi GPS consenti et rejeu de trajet.
- Référentiel et évaluation des compétences.
- Livret d'apprentissage numérique.
- Historique et graphiques de progression.
- Notes privées du moniteur.
- Banque de questions et QCM.
- Examens blancs.
- Résultats des examens pratiques.
- Score de préparation à l'examen.
- Génération des PDF pédagogiques.
- Signature numérique.
- Gamification.
- Mode hors-ligne et synchronisation.

M3 possède les évaluations, les compétences et les examens. Ses interfaces de conduite appellent les services de M2 pour les transitions et les horodatages acceptés des leçons, y compris lors d'une synchronisation. Les relevés de kilométrage et de carburant saisis dans ces interfaces sont enregistrés par les services de M4. M3 utilise M1 pour l'identité, les heures et les quotas d'examens blancs.

### Membre 4 - Flotte, supervision et intégration

**Dossiers back-end :** `fleet/`, `notifications/`, `dashboard/`, `communication/`.

**Dossiers Flutter :** `features/fleet/`, `features/notifications/`, `features/dashboard/`, `features/communication/`.

**Responsabilités :**

- Gestion des véhicules, kilométrage et carburant.
- Gestion des incidents, réparations et entretiens.
- Assurances et contrôles techniques.
- Maintenance prédictive.
- Dashboard administrateur, statistiques et indicateurs.
- Rapports d'activité PDF, CSV et Excel.
- Notifications push et email.
- Rappels automatiques.
- Messagerie interne et annonces.
- Feedbacks et signalements.
- API météo et bouton d'urgence.
- Docker et environnement de développement.
- GitHub Actions et CI/CD.
- Coordination de l'intégration et du déploiement.

M4 possède l'état des véhicules, les notifications et les statistiques. Il expose l'aptitude des véhicules à M2 et l'enregistrement des relevés à M3. Il consomme les faits publiés par les autres domaines pour les notifications et les projections statistiques. Une panne est enregistrée par M4 ; la décision de réaffectation des leçons appartient à M2.

Docker, GitHub Actions et le déploiement sont des responsabilités futures : aucune configuration n'est créée à cette étape.

## 3. Organisation interne et dépendances de code

### Back-end

Chacun des 12 modules métier, hors `common/` et `security/`, contient :

```text
module/
├── web/
│   ├── controller/
│   └── dto/
├── application/
│   ├── service/
│   └── mapper/
├── domain/
│   ├── model/
│   └── port/
└── infrastructure/
    └── persistence/
        ├── entity/
        └── repository/
```

Le domaine porte les modèles et les ports sans dépendre de Spring MVC ou de JPA. Les services applicatifs orchestrent les cas d'usage via les ports. Les adaptateurs de persistance implémentent les ports ; les entités JPA restent internes à l'infrastructure. La couche web utilise des DTO distincts des modèles et des entités persistées. Les mappers assurent les conversions aux frontières sans inverser les dépendances vers l'infrastructure.

Le point de composition assurera l'injection des implémentations. `common/` et `security/` restent sans découpage métier artificiel. Des dossiers de tests sont réservés pour les 14 modules sous `backend/src/test/java/com/edudrive/`.

### Flutter

Chacune des 11 fonctionnalités contient :

```text
feature/
├── presentation/
│   ├── pages/
│   ├── widgets/
│   └── state/
├── domain/
│   ├── entities/
│   ├── repositories/
│   └── usecases/
└── data/
    ├── datasources/
    ├── models/
    └── repositories/
```

La présentation appelle les cas d'usage du domaine. Les repositories du domaine sont des abstractions ; les repositories de `data/` les implémentent. Le domaine reste indépendant des widgets, du réseau et du stockage. La composition choisira les implémentations réelles ou simulées.

`mobile/lib/core/` réserve `network/`, `config/`, `routing/`, `theme/`, `errors/`, `widgets/` et `localization/`. Un dossier de tests par fonctionnalité est réservé sous `mobile/test/features/`.

### Emplacements communs

- `database/migrations/` : emplacement unique des futures migrations de tous les domaines, coordonnées pour éviter les collisions ; aucun script SQL n'est créé.
- `database/fixtures/` : futurs jeux de données de test et de démonstration.
- `docs/uml/`, `docs/architecture/`, `docs/api/` : documentation future.
- `postman/` : futures collections et exemples.
- `.github/workflows/` : futurs workflows, actuellement sans configuration.

Les dossiers feuilles sans contenu sont suivis grâce à un fichier `.gitkeep` vide. Les parents contenant déjà des sous-dossiers n'ont pas besoin de ce fichier.

## 4. Responsabilités communes

Les éléments suivants nécessitent une coordination entre les quatre membres :

- Architecture générale.
- Conception UML.
- Schéma de la base de données.
- Contrats API REST.
- Dossiers `backend/src/main/java/com/edudrive/common/` et `mobile/lib/core/`.
- Navigation et thème graphique.
- Internationalisation FR, AR avec RTL et EN.
- Accessibilité.
- Conventions de développement.
- Documentation Swagger et Postman.
- Tests et intégration.
- Données de démonstration.
- Documentation technique.
- APK final.
- Vidéo et présentation de soutenance.

Chaque membre reste responsable du développement **Full Stack**, des migrations, des tests et de la documentation de son propre domaine métier. La coordination de M4 ne transfère pas à M4 la correction ou les tests des autres modules.

D'après la matrice du guide, p. 35, les pilotes assemblent les contributions sans remplacer leurs auteurs :

| Livrable commun | Pilote | Contributions et vérification |
| --- | --- | --- |
| Sources Spring Boot, contrats OpenAPI et recette | M2 | Les quatre membres fournissent modules, contrats et tests |
| Sources Flutter et parcours commun | M3 | Chaque membre fournit et valide ses fonctionnalités |
| Base, migrations, Postman et données de démonstration | M1 | Chaque membre fournit ses migrations, exemples et fixtures |
| UML de cas d'utilisation et de séquence | M3 | Revue des parcours par les quatre membres |
| UML de classes et patterns | M1 | Chaque membre justifie ses choix |
| UML d'états et de composants | M2 | M1 et M3 relisent les états ; revue collective des ports |
| UML de déploiement, Docker et CI/CD | M4 | Chaque membre maintient les commandes de ses vérifications |
| APK final | M3 | M4 construit la livraison ; M1 et M2 installent et testent |
| Documentation technique | M4 | Contributions techniques des quatre membres |
| Vidéo de démonstration | M3 | Démonstration des quatre profils avec les quatre membres |
| Présentation de soutenance | M1 | Les quatre membres contribuent et présentent |

## 5. Dépendances entre domaines

**Aucun membre ne modifie directement les tables ou les repositories d'un autre domaine.** Toute lecture ou commande intermodule passe par les interfaces publiques du domaine concerné, ou par ses événements documentés. Une clé étrangère ne donne aucun droit d'écriture. Les modules partagent un processus Spring Boot et une base PostgreSQL ; les échanges internes ne nécessitent pas d'appels REST entre modules.

Les noms des ports ci-dessous sont des propositions du guide, p. 15, et ne correspondent à aucun code créé.

| Consommateur | Fournisseur / propriétaire | Besoin et frontière de responsabilité |
| --- | --- | --- |
| M2, M3 | M1 - comptes et dossiers | Identité, droits, élève actif et référent via un port tel que `StudentAccess` |
| M2 | M1 - forfaits | Retenir, libérer et régler les heures via `PackageLedger` ; M2 décide du cycle de leçon, M1 écrit le registre |
| M3 | M1 - forfaits | Heures et quotas de blancs via `ExamCredit`, sans écriture directe |
| M2 | M4 - flotte | Vérifier l'aptitude du véhicule via `FleetEligibility` ; M2 conserve les allocations horaires |
| M3 | M2 - leçons et sessions | Lire les leçons, durées et sessions ; démarrer, arrêter ou déclarer absent via `LessonLifecycle` |
| M3 | M4 - relevés | Enregistrer kilométrage et carburant via le service public de flotte |
| M2 | M3 - examens | Lire score et éligibilité via `Readiness` pour planifier les examens pratiques |
| M1, M2, M3 | M4 - notifications | Demander une diffusion ou publier des faits métier ; M4 gère les envois et leurs reprises |
| M4 | M1, M2, M3 | Construire statistiques et rapports à partir des lectures publiques et événements autorisés |
| M2 | M4 - événement de flotte | Consommer l'indisponibilité d'un véhicule, puis décider des réaffectations |
| M1 | M2, M3, M4 | Recueillir leurs contributions publiques à l'export et à la suppression des données personnelles |

Dans le diagramme, une flèche pleine va du consommateur vers le fournisseur ; une flèche pointillée va du producteur d'un fait vers son consommateur.

```mermaid
flowchart LR
    M1["M1 - Comptes, dossiers et forfaits"]
    M2["M2 - Reservations, affectations et etats"]
    M3["M3 - Evaluations, competences et examens"]
    M4["M4 - Flotte, notifications et statistiques"]
    M2 -->|"Identite et registre des heures"| M1
    M3 -->|"Identite, heures et quotas"| M1
    M2 -->|"Aptitude du vehicule"| M4
    M3 -->|"Transitions et sessions"| M2
    M3 -->|"Releves du vehicule"| M4
    M2 -->|"Score et eligibilite"| M3
    M1 -.->|"Faits comptes et forfaits"| M4
    M2 -.->|"Faits lecons et planning"| M4
    M3 -.->|"Faits evaluations et examens"| M4
    M4 -.->|"Vehicule indisponible"| M2
```

Les dépendances fonctionnelles M2/M3 ne doivent pas conduire à des appels synchrones circulaires : M3 fournit d'abord une lecture autonome du score et de l'éligibilité, M2 raccorde les sessions pratiques, puis M3 rattache les résultats aux sessions. Les contrats seront validés ensemble avec des exemples et des substituts de test (accord C0 du guide). Idempotence, versions, transactions et événements devront être convenus avant le développement des commandes sensibles.

## 6. Organisation GitHub

Cette stratégie est documentée pour les étapes suivantes. Aucun dépôt, aucune branche, aucun commit et aucun push ne sont créés ici.

| Branche / préfixe | Usage | Responsable |
| --- | --- | --- |
| `main` | Version stable | Équipe |
| `develop` | Intégration des fonctionnalités testées | Équipe |
| `feature/auth-admin-*` | Fonctionnalités d'authentification et d'administration | M1 |
| `feature/planning-*` | Fonctionnalités de réservation et de planification | M2 |
| `feature/pedagogy-*` | Fonctionnalités pédagogiques et examens | M3 |
| `feature/fleet-*` | Fonctionnalités de flotte, supervision et intégration | M4 |
| `fix/*` | Corrections ciblées | Propriétaire du domaine concerné |

Privilégier une branche courte par fonctionnalité, issue du dernier `develop`, avec un suffixe explicite pouvant inclure le numéro d'issue.

Chaque modification doit être intégrée via une **Pull Request**, accompagnée des tests correspondants et relue par **un autre membre**. La PR décrit le problème, les changements, les dépendances et les vérifications effectuées. Pour une modification documentaire ou de structure, elle joint les contrôles adaptés à ce périmètre.

Après accord indépendant et réussite des contrôles applicables, intégrer dans `develop` ; le guide propose une fusion squash pour ces branches. La livraison passe par une PR de `develop` vers `main` après recette, avec commit de fusion conservant l'ascendance. Une correction repasse par une branche `fix/*`, une PR, une revue et les tests.

Les protections de branches et les contrôles CI seront configurés ultérieurement, selon les possibilités du dépôt. Leur disponibilité reste à vérifier ; la CI n'est pas configurée à cette étape.

### Conventions de commits

| Préfixe | Usage |
| --- | --- |
| `feat:` | Nouvelle fonctionnalité |
| `fix:` | Correction |
| `docs:` | Documentation |
| `test:` | Tests |
| `refactor:` | Réorganisation sans changement fonctionnel |
| `chore:` | Maintenance et outillage |

Les dossiers communs peuvent être modifiés par les différents membres **après coordination et revue de code**. Les changements touchant `common/`, `core/`, le routeur, les migrations communes, les dépendances ou les futurs fichiers d'exploitation doivent être signalés aux membres concernés.

```mermaid
flowchart TD
    A["Issue et criteres acceptes"] --> B["Partir du dernier develop"]
    B --> C["Branche courte feature/* ou fix/*"]
    C --> D["Modification et verifications adaptees"]
    D --> E["Pull Request vers develop"]
    E --> F["Revue par un autre membre et controles"]
    F --> G{"Accord et controles reussis ?"}
    G -->|"Non"| D
    G -->|"Oui"| H["Fusion dans develop"]
    H --> I["Recette integree"]
    I --> J{"Recette validee ?"}
    J -->|"Non"| K["Issue de correction et branche fix/*"]
    K --> D
    J -->|"Oui"| L["PR de livraison develop vers main"]
    L --> M["Revue et controles de livraison"]
    M --> N{"Livraison approuvee ?"}
    N -->|"Non"| K
    N -->|"Oui"| O["Fusion dans main - version stable"]
```

## 7. Décisions ouvertes à valider par l'équipe

Les propositions du guide ne sont pas transformées en décisions définitives par la création de dossiers.

| Sujet | Décision à valider | Pilote |
| --- | --- | --- |
| Versions des références | Confirmer que le cahier sans suffixe est la version demandée `(2)` | Équipe |
| Calendrier et capacité | Faire confirmer les dates par l'enseignant et les disponibilités réelles ; le calendrier de neuf semaines du guide est conditionnel | M1, puis équipe |
| État Flutter et navigation | Riverpod reste proposé, à confirmer ; choisir la solution de routage et la composition des dépendances | M3, puis équipe |
| Délais et flash | Fuseau de l'école, deux jours calendaires ou 48 h, exception pour les créneaux flash, durée de l'offre et urgence | M2 |
| Facturation et absences | Valider le registre en minutes entières, retenue à la confirmation, durée facturable réelle ou planifiée, arrondi, dépassement, pénalité de 90 min, justificatifs et dérogations | M1 + M2 |
| États et lieux | Valider les arcs du modèle à sept états, durée des places provisoires, capacité des lieux et reports soumis à arbitrage | M2 |
| GPS et urgence | Distinguer trace de leçon, partage d'approche et position d'urgence ; valider consentement, portée, destinataires, conservation et refus du GPS | M3 + M4 |
| Examens et signatures | Pondérations et seuil du score, données insuffisantes, crédit d'examen et preuve de signature sur écran | M3 |
| Données et conservation | Concilier export, suppression, audit, destinataires et durées de conservation ; faire valider les obligations applicables avant données réelles | M1 |
| Services externes | Choisir météo, push/email, stockage privé, cartographie, bibliothèque PDF et substituts locaux | M4 avec M3 pour les PDF pédagogiques |
| Exploitation et contrats | Valider reprise, idempotence, événements, gestion des clés, versions d'outillage et disponibilité des protections GitHub | M4 et équipe |
| Indicateurs | Définir formule, période, dénominateur et résultat en cas de données insuffisantes pour chaque KPI | M4 |

### Écarts et points d'attention issus des références

- **Version du cahier** : seul `EduDrive Manager - Cahier des charges.pdf` a été trouvé ; aucune équivalence avec la version `(2)` n'est affirmée.
- **Calendrier incohérent** : le cahier, §7.1, p. 11, indique constitution des groupes le 20/12/2026, remise le 03/01/2026 et soutenance à compter du 04/01/2026. La remise et la soutenance précèdent la constitution ; le guide, p. 33, demande confirmation sans supposer une autre année.
- **États d'une leçon** : le cahier résume cinq états en §3.2.2 et en énumère sept au §4 ; le guide, p. 20, reprend les sept états mais laisse les transitions à valider. M2 conserve l'autorité métier.
- **Géolocalisation** : le cahier limite le suivi à la leçon tout en prévoyant partage d'approche et urgence. Le guide, p. 39, demande de clarifier ces usages avant leur réalisation.
- **Base de données** : le cahier permet PostgreSQL ou MySQL ; PostgreSQL est le choix explicite de l'équipe dans la demande et le guide.
- **Arborescence du guide, p. 21** : le README et le `.gitignore` préexistants sont conservés ; le README renvoie à la répartition actuelle. CODEOWNERS, modèle de PR, fichiers Docker et environnement restent différés. Les anciens dossiers et la copie obsolète `docs/REPARTITION.md` ont été retirés. Aucune initialisation Spring Boot, Flutter ou CI n'est effectuée.
- **Migrations** : seul `database/migrations/` est réservé. La future copie vers le classpath du JAR, proposée dans le guide, n'est pas configurée.
- **Découpage interne** : les sous-dossiers détaillés de la demande sont créés dans tous les modules métier et toutes les fonctionnalités Flutter. Les dossiers techniques `common/` et `security/` restent sans structure métier artificielle.

## 8. Limite de cette livraison

L'arborescence est accompagnée de ce document et de fichiers `.gitkeep` vides. Le README et le `.gitignore` préexistants sont conservés ; le README a été aligné sur cette répartition. Aucun fichier Java, Dart, SQL, manifeste de dépendances, configuration Docker ou workflow GitHub Actions n'est créé. Aucune fonctionnalité métier, interface graphique ou API n'est implémentée.

L'initialisation technique et le développement attendent les prochaines instructions.
