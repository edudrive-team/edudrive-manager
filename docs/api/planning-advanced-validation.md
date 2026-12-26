# Validation du back-end avancé M2

Exécution réelle du 16 décembre 2026, Java 17.0.21.1, Maven Wrapper 3.9.16, PostgreSQL 17.12 dans Docker. Base utilisée : **edudrive_test**, distincte de la base de développement.

Commande : `backend/mvnw.cmd -B -ntp verify`, avec DB_URL et TEST_DB_URL dirigées vers edudrive_test.

**BUILD SUCCESS — 221 tests, 0 échec, 0 erreur, 0 ignoré.** Durée Maven : 1 min 31 s. Le JAR Spring Boot a été généré.

| Groupe | Tests |
| --- | ---: |
| Socle existant (réservation, modèle, persistance, garde-fou, HTTP, démarrage, planning) | 129 |
| AdvancedPlanningTests | 74 |
| AdvancedProviderTests | 2 |
| FlashCohortTests | 2 |
| FlashPolicyTests | 2 |
| IcsTests | 4 |
| PlanningSocketTests | 8 |
| **Total** | **221** |

Scénarios validés : disponibilité réelle des suggestions, référent et proximité fournis par un contrat de test, absence de localisation, refus d'une suggestion devenue occupée, propositions sans modification de la leçon ; confidentialité et idempotence de l'attente ; priorité d'examen et ancienneté ; consentement et expiration flash ; cohorte avec deux confirmations concurrentes ; retenue unique et rollback après erreur de forfait ; annulation tardive arbitrée ouvrant une offre après commit, reprise après indisponibilité M3 ; capacité d'examen concurrente ; conflits leçon/examen dans les deux sens et par SQL direct ; reports atomiques, annulations et congés ; identifiants transmis au contrat M3 ; boîte d'envoi durable et identifiant commun de dédoublonnage.

WebSocket : vraies connexions HTTP/WebSocket sur port aléatoire, périmètre élève/personnel, identité révoquée, refus anonyme et origine étrangère, refus des jetons URL, visibilité uniquement après commit, rollback sans diffusion, reconnexion. L'authentification simulée par filtre est exclusivement dans le code de test.

ICS : UTC, identifiant stable, version, annulation, caractères réservés, injection par retour à la ligne, CRLF et pliage Unicode à 75 octets. L'export d'une désinscription annule uniquement l'événement du candidat concerné avec un UID stable et une séquence supérieure. L'import dans une application native n'a pas été effectué.

Artefacts locaux ignorés : `backend/target/planning-advanced-verify.log`, `backend/target/surefire-reports/` et `backend/target/backend-0.0.1-SNAPSHOT.jar`.

Limites de recette : fournisseurs M1/M3/M4 réels non intégrés dans develop, authentification du handshake navigateur à raccorder à M1, transport WebSocket à une seule instance, essais sur deux téléphones et import calendrier natif à réaliser en équipe. Les lieux de rendez-vous sont des suggestions de M1 ; aucune ressource de lieu exclusive n'est réservée.

La collection Postman a été validée en JSON : 17 requêtes, corps et variables cohérents. Un démarrage local du JAR a également confirmé Swagger HTTP 200, 17 opérations avancées exposées et HTTP 503 PROVIDER_UNAVAILABLE sans M1. Le processus de vérification a été arrêté.

Aucun commit, push, Pull Request ou fusion n'a été réalisé par l'agent.
