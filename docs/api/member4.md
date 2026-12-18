# Contrats M4 — socle

## Parc et contrats intermodules

| Appelant | Contrat | Règle de frontière |
| --- | --- | --- |
| M2 | `GET /api/fleet/vehicles/{id}/eligibility?onDate=...` | Renvoie `eligible` et les motifs mécaniques ou documentaires. M2 conserve les réservations horaires et choisit les réaffectations. |
| M3 | `POST /api/fleet/vehicles/{id}/readings` avec `source: LESSON` | Enregistre le kilométrage et le carburant de la leçon sans modifier le cycle d'état de cette leçon. |
| M2 | `ReminderScheduler.rescheduleLesson(lessonId, recipientId, newStart, generation)` | Annule les rappels encore en attente et recalcule H-8/H-1. `generation` est la version de planning et rend les relectures idempotentes. |
| M1, M2, M3 | `NotificationDispatcher.enqueue(recipient, type, title, body, idempotencyKey)` | Crée une entrée du centre et des tentatives selon les préférences. L'appelant fournit une clé stable pour l'événement. |

## Indisponibilité d'un véhicule

`FleetService.reportIncident` écrit l'incident, passe le véhicule `OUT_OF_SERVICE` et ajoute `fleet.vehicle.unavailable` dans `fleet_outbox` dans **la même transaction**. Sa résolution écrit également `fleet.incident.resolved` avec le nouvel état d'aptitude. Le relais ne publie ces événements qu'après validation de leurs écritures. L'identifiant d'événement sert de clé d'idempotence ; les consommateurs doivent dédupliquer les relectures.

M2 reçoit le fait, décide seul du traitement des affectations et fournit les destinataires après réaffectation au service de notifications. M4 ne modifie ni les leçons ni leurs créneaux.

Les fournisseurs push/email sont appelés par le planificateur après que la notification et la tentative ont été persistées. Les erreurs réessaient avec un délai exponentiel plafonné ; une tentative arrive à l'état `FAILED` après huit échecs. Les adaptateurs livrés sont simulés pour le développement.

## API exposée

- `POST /api/fleet/vehicles`, `GET /api/fleet/vehicles`, `GET /api/fleet/vehicles/{id}`, `PATCH .../status` (statuts bloquants; le retour à disponible passe par la résolution de l'incident ou la clôture de l'entretien)
- `POST /api/fleet/vehicles/{id}/readings`, `GET .../readings`
- `POST /api/fleet/vehicles/{id}/incidents` (**en-tête requis** `Idempotency-Key`), `GET .../incidents`, `POST .../incidents/{incidentId}/resolve`
- `POST /api/fleet/vehicles/{id}/photos` (multipart, JPEG/PNG/WebP, 8 Mo maximum), `GET /api/fleet/photos/{photoId}`
- `POST /api/fleet/vehicles/{id}/maintenance`, `GET .../maintenance`, `POST .../maintenance/{maintenanceId}/complete`
- `POST /api/fleet/vehicles/{id}/insurance`, `POST .../inspections`, `POST .../repairs`, `POST .../repairs/{repairId}/complete`
- `GET /api/notifications?userId=...`, `POST /api/notifications/{id}/read?userId=...`, `GET/PUT /api/notifications/preferences?userId=...`
- `GET /api/dashboard/fleet`, `GET /api/dashboard/fleet.csv`

Le projet source initial ne contenait pas encore le module d'identité et RBAC de M1. Le centre accepte donc un `userId` en entrée pour la démonstration, et la création publique d'incident ne renseigne pas encore `reportedBy`. Ces valeurs devront venir du principal authentifié quand M1 fournira son contrat, avant d'exposer les données réelles.

## Étape ultérieure

Les conversations dossier/leçon, le feedback 1–5, les alertes d'urgence/approche et le point d'accès météo simulé sont désormais présents dans le module `communication/` et l'écran Flutter correspondant. La géolocalisation d'approche n'enregistre aucune coordonnée tant que le consentement, la portée, les destinataires et la conservation ne sont pas validés avec l'équipe. Heatmap, indicateurs pédagogiques avancés, exports PDF/XLSX et fournisseurs réels restent à compléter ; le CSV de parc est disponible.

Routes de communication :

- `GET/POST /api/communication/conversations/{DOSSIER|LESSON}/{contextId}` ; l'envoi demande `Idempotency-Key` et les messages notifient le destinataire.
- `POST /api/communication/feedback` avec note obligatoire de 1 à 5 ; `GET /api/communication/lessons/{lessonId}/feedback`.
- `POST /api/communication/alerts`, `GET /api/communication/alerts/open`, `POST /api/communication/alerts/{id}/acknowledge|resolve`.
- `GET /api/communication/weather?area=...` utilise la réponse météo simulée.
