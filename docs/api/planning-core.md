# Back-end principal M2 : réservation et planification

## Périmètre et état de l'intégration

Les modules `booking/` et `planning/` implémentent la persistance, les disponibilités, les congés, les réservations, les transitions, les reports et les arbitrages. Aucun compte, forfait ou véhicule n'est développé ici.

**Le serveur démarre sans M1/M4, mais les appels métier refusent explicitement de fonctionner sans leurs fournisseurs.** Une absence de `StudentAccess` produit HTTP 503 `PROVIDER_UNAVAILABLE`. Avec ce fournisseur mais sans principal authentifié, HTTP 401. Il n'existe aucun fournisseur permissif de production. Les substituts vivent exclusivement dans `src/test/java/`.

Les interfaces M1 et M4 présentes sur leurs branches doivent être raccordées par des adaptateurs vers les ports ci-dessous ; aucune branche de collègue n'est fusionnée automatiquement.

## Contrats publics à partager

Ports dans `com.edudrive.booking.domain.port` :

| Port | Fournisseur / consommateur | Contrat |
| --- | --- | --- |
| StudentAccess | M1 fournit | Résoudre le principal authentifié ; vérifier les permissions avec élève/moniteur issus de la leçon ; contrôler l'éligibilité et la qualification par catégorie. |
| PackageLedger | M1 fournit | Lire le disponible, retenir, libérer et régler des minutes avec lessonId et commandId. |
| FleetEligibility | M4 fournit | Vérifier véhicule, catégorie, état et échéances pour l'intervalle demandé. |
| LessonLifecycle | M2 fournit à M3 | Lire, démarrer et terminer : acteur authentifié, identifiant de commande et version attendue obligatoires. |
| LessonEvents | M2 fournit à M4 | Lire au plus 1000 faits en attente et acquitter après livraison ; M4 déduplique par eventId. |
| VehicleUnavailabilityListener | M2 fournit à M4 | Signaler un véhicule indisponible sur une période ; renvoyer les leçons actives concernées et écrire un fait idempotent par leçon. |

### Conditions indispensables à l'atomicité

- M1 doit utiliser **la même base, le même DataSource et la même transaction Spring** que M2 pour les retenues et règlements. Pas de `REQUIRES_NEW`, d'appel réseau financier ou de commit anticipé.
- M1 verrouille le forfait, déduplique les commandes et garantit une clôture unique par leçon. `settle` remplace la retenue par le débit applicable ; `release` libère la retenue.
- La permission `OVERRIDE_BALANCE` doit vérifier la dérogation métier autorisée et sa traçabilité chez M1 ; le booléen HTTP ne constitue jamais une autorisation. M1 conserve cette autorisation avec la retenue : elle couvre le règlement du volume déjà autorisé, mais aucun dépassement supplémentaire sans nouvelle dérogation.
- M4 doit maintenir son contrôle d'aptitude sous verrou jusqu'au commit afin de sérialiser une panne concurrente et une confirmation.
- M2 ne lit ni n'écrit les repositories des autres domaines. Les tables `m2_test_*` sont des fixtures financières de test, jamais des migrations ni des tables de production.

Les faits de notification sont écrits dans `booking_events` dans la transaction métier. Leur livraison push/email, le worker et ses reprises appartiennent à M4. Une panne n'annule pas automatiquement une leçon : le secrétaire choisit une réaffectation ou un arbitrage. Une nouvelle confirmation et un démarrage revérifient l'aptitude du véhicule.

## Hypothèses métier à valider collectivement

- Délai initial : **48 heures réelles**, configurable par `edudrive.booking.minimum-notice` / `EDUDRIVE_BOOKING_MINIMUM_NOTICE`, valeur ISO `PT48H`.
- Fuseau des calendriers : `Africa/Casablanca`, configurable par `edudrive.planning.zone`. Les dates HTTP sont ISO 8601 avec décalage ; PostgreSQL conserve les instants en TIMESTAMPTZ, à la microseconde. Le décalage original n'est pas conservé en base.
- Durées de type : 30, 60 ou 90 minutes exactement. Chaque leçon fige le nom, la catégorie et la durée de son type.
- Les plages de moniteur sont des périodes concrètes, sans récurrence automatique. Les plages disponibles contiguës peuvent se combiner ; une indisponibilité ou un congé approuvé bloque l'intervalle.
- Les créneaux sont calculés sur une grille de 30 minutes. Sans vehicleId, un résultat représente la disponibilité du moniteur ; un véhicule reste à choisir et à contrôler.
- `SCHEDULED`, `CONFIRMED` et `IN_PROGRESS` occupent les ressources. `REQUESTED`, `CANCELLED`, `COMPLETED` et `ABSENT` ne les bloquent pas. L'expiration automatique des planifications non confirmées reste à définir.
- Annulation gratuite à **24 heures incluses**. À moins de 24 heures, passer par une demande de modification et une décision motivée du secrétaire.
- Annulation tardive personnelle et absence non justifiée : durée planifiée débitée. Météo, panne école et absence justifiée validées par le secrétaire : libération sans pénalité.
- Fin de séance : durée réelle, arrondie à la minute supérieure. Un dépassement sans crédit refuse la clôture et conserve la leçon en cours jusqu'à arbitrage/autorisation M1.
- Constat d'absence autorisé à partir du début prévu, sans délai de grâce automatique. Les justificatifs et le délai exact restent à convenir.
- Démarrage uniquement pendant l'intervalle planifié, par le moniteur affecté ou un acteur habilité. Une séance encore en cours bloque le démarrage suivant pour ces ressources, même si son horaire prévu est dépassé.
- Le report conserve lessonId, type figé et durée. Le disponible est vérifié avant l'écriture du nouvel horaire ; l'ancienne réservation est conservée en cas d'échec. Un report approuvé peut déroger aux 48 heures, mais doit rester futur.
- Les commandes hors ligne datées par M3 nécessiteront un contrat spécifique ; les horaires réels sont ici horodatés par le serveur.

## State Pattern et fiabilité

Transitions autorisées :

- REQUESTED vers SCHEDULED ou CANCELLED.
- SCHEDULED vers CONFIRMED ou CANCELLED.
- CONFIRMED vers IN_PROGRESS, CANCELLED ou ABSENT.
- IN_PROGRESS vers COMPLETED.
- COMPLETED, CANCELLED et ABSENT sont terminaux.

`LessonStates` porte les comportements du State Pattern ; `Lesson` conserve les invariants. Un changement financier et la modification de la leçon sont atomiques.

Chaque commande de réservation exige `Idempotency-Key: UUID` et chaque modification exige `expectedVersion`. Conserver la même clé et le même corps lors d'un retry. Le reçu persistant empêche un second effet ; un rejeu renvoie l'état courant de la même leçon. Une clé avec un autre contenu/auteur est refusée. Une version périmée produit 409.

Les contraintes PostgreSQL d'exclusion utilisent des intervalles `[début, fin[` pour l'élève, le moniteur et le véhicule. Elles autorisent les leçons adjacentes et protègent aussi les écritures concurrentes directes. Les verrous transactionnels ordonnés coordonnent disponibilités, congés, affectations et opérations financières.

## API REST et sécurité

Préfixe : `/api/v1`. Swagger : `/swagger-ui/index.html`, description JSON : `/v3/api-docs`.

| Méthode et chemin | Usage |
| --- | --- |
| GET /lesson-types ; POST /lesson-types ; PUT /lesson-types/{id} | Catalogue des types |
| POST /availabilities ; POST /unavailabilities | Plages moniteurs |
| POST /leave-requests ; POST /leave-requests/{id}/decisions | Congés et validation |
| GET /instructor-periods ; PUT ou DELETE /instructor-periods/{id} | Consultation, modification et annulation logique des plages |
| GET /slots | date, lessonTypeId, instructorId/durationMinutes/studentId/vehicleId optionnels |
| GET /calendars/daily ; GET /calendars/weekly | date et filtres de ressources |
| GET /calendars/global | start/end, 31 jours maximum, permission secrétaire/admin même avec filtres |
| POST /bookings ; GET /bookings | Demande ou confirmation atomique, recherche par période |
| GET /lessons/{id} | Lecture autorisée |
| POST /lessons/{id}/schedule ; POST /lessons/{id}/confirmations | Affecter puis confirmer |
| PUT /lessons/{id}/assignments ; POST /lessons/{id}/reschedules | Réaffecter ou reporter |
| POST /lessons/{id}/starts ; POST /lessons/{id}/completions | Séance |
| POST /lessons/{id}/cancellations ; POST /lessons/{id}/absences | Annulation ou absence |
| POST /lessons/{id}/change-requests ; GET /change-requests | Arbitrages |
| POST /change-requests/{id}/decisions | Décision motivée |

La validation des jetons et la création du principal serveur restent à intégrer par M1. La déclaration Bearer dans Swagger ne valide pas un JWT. Aucun en-tête X-Actor-Id, actorId JSON ou rôle transmis par le client n'est utilisé pour accorder des droits.

Réponses : 400 données/règles invalides ; 401 principal absent ; 403 droit refusé ; 404 objet absent ; 409 conflit, version périmée, transition ou arbitrage requis ; 422 solde insuffisant ; 503 fournisseur absent. Les entités JPA et les détails SQL ne sont jamais renvoyés.

## Migrations, tests et démarrage

Migration : `database/migrations/V20261214160000_2__planning_core.sql`. Tables M2 : lesson_types, lessons, instructor_periods, lesson_change_requests, booking_commands et booking_events. L'extension btree_gist nécessite un compte autorisé lors du déploiement. Les FK vers les tables M1/M4 seront ajoutées après coordination.

Sélectionner Java 17 et charger les quatre variables du .env comme indiqué dans le README, puis depuis la racine :

```powershell
docker compose up -d --wait postgres
# Seulement si cette base de test n'existe pas encore :
docker compose exec -T postgres createdb -U edudrive edudrive_test

$env:DB_URL = 'jdbc:postgresql://127.0.0.1:5432/edudrive_test'
Set-Location backend
.\mvnw.cmd verify
```

Les tests métier refusent une base dont le nom ne finit pas par `_test`. Ils utilisent les vrais verrous et contraintes PostgreSQL. Les fournisseurs M1/M4 simulés et leurs tables m2_test_* sont réservés à cette base. La classe de démarrage commune utilise la connexion du processus : conserver DB_URL vers edudrive_test pour toute la commande verify.

Pour démarrer sur la base de développement, remplacer DB_URL par `jdbc:postgresql://127.0.0.1:5432/edudrive`, puis `mvnw.cmd spring-boot:run`. L'application pourra afficher Swagger et un refus 503 des opérations métier tant que M1 n'est pas raccordé.

## Postman

Importer `postman/planning-core.postman_collection.json`. Renseigner baseUrl, accessToken et les UUID réels M1/M4. Les réponses réussies enregistrent lessonTypeId, lessonId, version, periodId ou changeRequestId. Choisir les scénarios correspondant à l'état courant : ne pas enchaîner arrêt, annulation et absence sur la même leçon terminale.

Sans fournisseurs, les cas positifs de la collection échouent avec 503 : ce n'est pas un succès simulé. Après intégration, utiliser un compte secrétaire/admin pour la préparation, puis les jetons élève/moniteur appropriés. Pour vérifier un rejeu, conserver bookingCommandId ; le réinitialiser pour créer une autre réservation.

Les recommandations intelligentes, listes d'attente, créneaux flash, WebSocket, ICS, examens pratiques, Flutter et UML restent hors de cette livraison.
