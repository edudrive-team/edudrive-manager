# M2 — Back-end avancé

Branche de travail : `feature/planning-advanced`, créée depuis `origin/develop` au commit `b9426f5` (fusion de planning-core, PR #11). Les migrations et le comportement du socle sont conservés.

## Fonctionnement

- **Suggestions** : créneaux calculés à partir des disponibilités et des occupations réelles, avec contrôle M1 de l'élève, du permis et du forfait, et contrôle M4 des véhicules. Aucun créneau suggéré n'est réservé. Une confirmation repasse par BookingService et les exclusions PostgreSQL.
- **Replanification assistée** : propositions pour une leçon affectée et future, sans changer son élève ou son type. La leçon actuelle est exclue du calcul des occupations. Le secrétaire applique son choix par les demandes de modification et l'arbitrage du socle ; les événements de changement sont alors produits. Aucun remplacement n'est appliqué en silence.
- **Attente** : une entrée active par élève et type de leçon, fenêtre future limitée à 31 jours et filtres facultatifs moniteur/véhicule. Aucun blocage d'heures. Annulation logique et historique conservé.
- **Flash** : une annulation tardive approuvée, à moins de 24 heures, enregistre une tâche durable. Après commit, elle ouvre une offre si des candidats sont éligibles. Un échec de préparation ne peut pas annuler l'annulation de la leçon. Une reprise périodique traite les erreurs temporaires ; une offre sans candidat ou une ressource devenue indisponible est classée sans publication.
- **Cohortes flash** : candidats admissibles classés par date d'examen future fournie par M3, puis ancienneté d'inscription, puis UUID. Par défaut, 5 élèves sont invités ensemble pendant 10 minutes. Dans cette cohorte, le premier qui confirme gagne ; les cohortes suivantes ouvrent ensuite leur fenêtre. L'expiration est plafonnée au début de la leçon. Aucune prolongation implicite.
- **Confirmation flash** : Principal serveur, invitation ouverte, attente active, consentement `acceptShortNotice=true`, permis, disponibilité, flotte et forfait revérifiés. Un verrou de ligne sur l'offre, les verrous de ressources et les exclusions SQL garantissent une seule attribution. Leçon, retenue, attente satisfaite, reçu et événements sont atomiques. Rejouer la même commande retourne la même leçon, même après expiration.
- **Examens pratiques** : session avec moniteur, véhicule, catégorie, lieu textuel, capacité de 1 à 30 et intervalle de 24 h maximum. Les candidats doivent être admissibles selon M1 et prêts selon M3. Le forfait de conduite n'est pas débité. Annulation, report, réaffectation et désinscription conservent l'historique.
- **Occupation des examens** : par prudence, chaque candidat occupe toute la plage de la session. Le moniteur et le véhicule occupent cette même plage. Aucun ordre de passage, résultat, score ou examen blanc n'est créé par M2.

## Classement explicable

Version de règle `M2-1`, somme des points indiqués dans chaque réponse :

| Critère | Points |
| --- | --- |
| Moniteur préféré de la recherche | 40 |
| Moniteur référent fourni par M1 | 35 |
| Même moniteur que la dernière leçon terminée | 30 |
| Horaire préféré à 30 minutes près | 20 |
| Disponibilité habituelle déclarée par M1 | 15 |
| Habitudes observées, même jour et heure voisine sur 90 jours | 2 par occurrence, maximum 10 |
| Intervalle depuis la dernière leçon terminée | maximum(0, 15 − nombre de jours) |
| Proximité du rendez-vous consentie | maximum(0, 15 − plancher(distance en km)) |

Les ex æquo sont départagés par date, UUID moniteur, UUID véhicule. Recherche limitée à 7 jours, 5 moniteurs, 5 véhicules, 20 couples et 50 résultats. Sans données de localisation, le critère est explicitement annoncé comme non évalué. Il ne bloque pas la recherche et aucune coordonnée n'est inventée.

Le lieu retourné est une **suggestion de point de rendez-vous** issue de M1. Il n'est pas une salle ou une ressource exclusive réservée. La réservation d'un lieu à capacité limitée n'est pas couverte par les modèles actuels du socle.

## API REST

Préfixe `/api/v1/planning`. Swagger décrit les corps JSON et types. Tous les appels métier nécessitent le Principal authentifié par M1. Un UUID dans un corps ne donne jamais des droits. Aucun en-tête `X-Actor-Id` n'est accepté.

Toutes les mutations ci-dessous exigent `Idempotency-Key: <UUID>`. Les recommandations sont des lectures POST et n'en demandent pas.

| Méthode | Route | Fonction |
| --- | --- | --- |
| POST | /recommendations | Classer les créneaux disponibles |
| POST | /lessons/{id}/reassignment-proposals | Proposer des réaffectations autorisées |
| POST / GET | /waitlist | Inscription / consultation ; filtre studentId |
| POST | /waitlist/{id}/cancellations | Quitter l'attente |
| POST / GET | /flash-slots | Publication secrétaire / invitations actives par studentId |
| POST | /flash-slots/{id}/claims | Accepter l'offre et confirmer la leçon |
| POST | /flash-slots/{id}/cancellations | Retirer une offre non attribuée |
| POST / GET | /practical-sessions | Création / calendrier des sessions |
| PUT | /practical-sessions/{id} | Report ou réaffectation, avec version |
| POST | /practical-sessions/{id}/cancellations | Annulation avec version |
| POST / GET | /practical-sessions/{id}/registrations | Inscription / consultation des candidats |
| POST | /practical-registrations/{id}/cancellations | Désinscription |
| GET | /calendar.ics | Export des leçons et examens autorisés |

Les calendriers demandent start/end en ISO-8601 avec offset et acceptent studentId/instructorId. Période maximum : 31 jours. La vue globale nécessite VIEW_GLOBAL_CALENDAR. Un élève ne peut consulter que ses inscriptions ; le moniteur affecté et le personnel autorisé voient les candidats de leur session.

Exemple de recommandation :

```json
{
  "studentId": "<UUID élève>",
  "lessonTypeId": "<UUID type>",
  "fromDate": "2030-01-04",
  "days": 3,
  "instructorIds": ["<UUID moniteur>"],
  "vehicleIds": ["<UUID véhicule>"],
  "preferredInstructorId": "<UUID moniteur>",
  "preferredTime": "10:00",
  "limit": 10
}
```

Une mise à jour de session attend `{"version":0,"session":{...champs de SessionInput...}}`. Les créations et mises à jour de session respectent le préavis normal configurable du socle.

Erreurs : 400 données invalides, 401 non authentifié, 403 hors périmètre, 404 absent, 409 concurrence/état/version, 422 forfait insuffisant, 503 fournisseur requis absent. Les détails SQL ne sont pas exposés.

Les reçus avancés ont leur propre espace de clés ; ceux des réservations et confirmations flash restent dans booking_commands. Réutiliser une clé dans une même famille avec un contenu ou un acteur différent donne 409. Ne pas réutiliser volontairement une clé entre familles.

Collection manuelle : [planning-advanced.postman_collection.json](../../postman/planning-advanced.postman_collection.json). Elle exige des données réelles et des jetons M1 ; les fournisseurs de test ne font jamais partie du JAR de production.

## PostgreSQL et concurrence

Les nouvelles tables utilisent un adaptateur JDBC derrière des ports métier. Les entités JPA du socle restent utilisées pour les leçons et les disponibilités.

- Migration V20261216120000_2 : sessions, inscriptions, attente, offres, invitations, reçus, événements et planning_allocations.
- Migration V20261216123000_2 : tâches de préparation flash après annulation.
- Aucune modification de la migration planning-core déjà publiée.
- Les allocations communes sont alimentées par des triggers sur lessons, practical_sessions et practical_registrations. Les leçons existantes sont reprises à la migration.
- L'exclusion GiST porte sur type de ressource, UUID et intervalle [début, fin). Elle protège aussi les écritures SQL contournant l'application et les courses leçon/examen.
- Les occupations sont dérivées : leur remplacement transactionnel ne supprime pas l'historique métier.
- Le verrou de session sérialise les inscriptions et le trigger vérifie également la capacité.
- Une modification de disponibilité ou l'approbation d'un congé ne peut invalider une session déjà allouée.
- Les trois exclusions historiques des leçons sont conservées. Ne pas supprimer les triggers ni écrire directement dans planning_allocations.

## WebSocket

URL `/ws/planning`, protocole WebSocket natif JSON en lecture seule, sans STOMP ni SockJS.

Le handshake exige le Principal serveur déjà authentifié par M1. Les jetons en query string sont refusés. Pour un navigateur, M1 doit fournir une authentification compatible avec le handshake (par exemple une session serveur sécurisée) ; l'API WebSocket native du navigateur ne permet pas d'ajouter arbitrairement un en-tête Authorization. Aucun mécanisme JWT parallèle n'est créé par M2.

Les origines sont explicites, sans joker. Les droits et le Principal sont revérifiés à chaque événement ; une identité révoquée est déconnectée. Seuls les événements du périmètre autorisé sont transmis, après commit.

```json
{"eventId":"<UUID>","entityId":"<UUID>","type":"LessonConfirmed","version":1,"occurredAt":"2030-01-01T00:00:00Z"}
```

Le message ne contient ni identité d'élève, ni nom, ni forfait. Les clients dédoublonnent par eventId et regroupent les rafraîchissements d'une même entité/version. À chaque reconnexion, ils relisent le calendrier REST : le canal signale les changements, il ne rejoue pas un historique. Maximum : 200 connexions par processus, 5 par acteur ; envois sérialisés et tampon borné.

Le transport actuel est local à une instance Java. Plusieurs réplicas nécessiteront un transport partagé avant déploiement. La boîte d'envoi durable est indépendante de la présence des clients WebSocket.

Référence : [API WebSocket Spring](https://docs.spring.io/spring-framework/reference/web/websocket/server.html).

## ICS

Réponse text/calendar;charset=UTF-8, pièce jointe, Cache-Control private/no-store. UID stable par leçon et par session dans la vue du personnel ; dans la vue élève, UID stable par inscription pratique. La désinscription produit CANCELLED avec une séquence supérieure pour cette inscription, sans annuler la session des autres candidats. SEQUENCE suit la version de session, augmentée de 1 pour une inscription annulée ; dates UTC Z, lignes CRLF, texte échappé et pliage à 75 octets sans couper les caractères Unicode. Les annulations restent exportées comme CANCELLED ; les leçons demandées/planifiées sont TENTATIVE.

L'export conserve les instants ; le calendrier natif applique son fuseau d'affichage. Ce fichier est un instantané, sans URL d'abonnement publique ni jeton durable.

Référence : [RFC 5545](https://www.rfc-editor.org/rfc/rfc5545).

## Contrats et frontières

| Fournisseur / consommateur | Contrat |
| --- | --- |
| M1 → M2 | StudentAccess et PackageLedger existants ; mêmes autorisations, permis, solde et transactions |
| M1 → M2, optionnel | RecommendationPreferences : référent, habitudes et distances de rendez-vous consenties |
| M4 → M2 | FleetEligibility existant, revérifié à l'affectation et à la confirmation |
| M3 → M2 | ExamReadiness.assess(studentId, category) : préparation validée et prochaine date d'examen facultative |
| M2 → M3 | PracticalExamSchedule.forStudent : identifiants session/inscription, intervalle et statuts |
| M2 → M4 | PlanningNotifications.pending(limit)/acknowledge(eventId), livraison au moins une fois |

ExamReadiness doit renvoyer un instantané de préparation, sans rappeler une commande d'inscription M2. Le calcul du score, du seuil et la saisie des résultats restent exclusivement chez M3.

PlanningNotifications est un port intermodules de confiance, pas une API publique. Les événements sont écrits dans la transaction métier. M4 utilise l'identifiant d'entité pour relire les données pertinentes via les ports, et traite une invitation uniquement dans sa fenêtre, si l'offre est encore ouverte et l'attente active. Les informations opensAt/expiresAt sont disponibles dans AdvancedPlanningRepository.invitations(flashId). Convocations, rappels et push sont envoyés par M4 ; M2 n'envoie pas lui-même de message externe.

Les événements de leçon présents dans les deux journaux ont le **même eventId** afin que M4 puisse les dédoublonner. Chaque journal est acquitté séparément après traitement réussi. Les faits de session ayant un studentId ciblent ce candidat ; le fait général sans studentId sert au personnel/moniteur.

Sans fournisseur requis M1/M3/M4, les fonctions dépendantes échouent explicitement en 503. Le serveur et Swagger restent disponibles. Seules les préférences de classement sont facultatives. Aucun fournisseur permissif ou compte technique fictif n'est livré en production.

## Configuration

| Propriété | Valeur par défaut |
| --- | --- |
| edudrive.booking.minimum-notice | PT48H |
| edudrive.planning.zone | Africa/Casablanca |
| edudrive.planning.flash-short-notice-enabled | true |
| edudrive.planning.flash-invitation-duration | PT10M |
| edudrive.planning.flash-cohort-size | 5 |
| edudrive.planning.flash-scan-delay-ms | 60000 |
| edudrive.planning.websocket-origins | http://localhost:3000,http://localhost:5173,http://127.0.0.1:5173 |

L'exception flash est limitée à la route d'acceptation contrôlée et au consentement explicite. La désactiver bloque publication et acceptation flash, sans changer le préavis des réservations ordinaires. Après une erreur temporaire, la tâche est réessayable après une minute ; au-delà du début de la leçon, elle est classée expirée.

## Vérification locale et publication

Depuis la racine du dépôt, charger les quatre variables POSTGRES_* du .env local comme dans planning-core, puis :

```powershell
$env:JAVA_HOME = [Environment]::GetEnvironmentVariable('JAVA_HOME', 'Machine')
$env:PATH = (Join-Path $env:JAVA_HOME 'bin') + ';' + $env:PATH
$env:DB_URL = 'jdbc:postgresql://127.0.0.1:5432/edudrive_test'
$env:TEST_DB_URL = $env:DB_URL
Set-Location backend
.\mvnw.cmd -B -ntp verify
```

La base doit exister et son nom doit se terminer par _test. Les fixtures M1/M3/M4 sont strictement réservées aux tests. Ne jamais lancer les scénarios métier sur la base de développement. Les tests utilisent PostgreSQL réel, sans H2 ; les tests WebSocket établissent de vraies connexions sur un port aléatoire. Les assertions attendent certains refus SQL : une ligne ERROR de PostgreSQL dans le journal peut correspondre à un conflit volontairement testé. Le résultat Surefire final fait foi.

Les résultats de la dernière exécution sont consignés dans [planning-advanced-validation.md](planning-advanced-validation.md). Les rapports Surefire et les journaux restent dans backend/target/ ignoré.

Les essais de production intégrée avec les véritables fournisseurs M1/M3/M4, deux téléphones et l'import dans une application de calendrier restent une recette d'équipe. Aucun Flutter ni diagramme UML n'est ajouté.
