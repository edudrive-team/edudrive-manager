# Flutter M2 — Réservation et planification

## Base Git et socle commun

Travail dans mobile/, branche feature/planning-mobile, créée depuis origin/develop au commit b9426f5. Le dépôt était propre. Le 18 décembre 2026, les avances rapides autorisées ont reçu M1 (b832b8b), puis l’initialisation Flutter fusionnée par la PR #15 (b637015). Avant la seconde récupération, les 26 fichiers locaux qui recoupaient le socle ont été sauvegardés avec vérification SHA-256 dans backend/target/mobile-before-init-merge-20261218, dossier ignoré.

Vérification distante actualisée le 18 décembre : planning-core et M1 sont intégrés dans develop ; planning-advanced est publié au commit 9c47246, mais **n'est pas encore fusionné dans develop**. Aucun commit, push ou Pull Request n’a été exécuté automatiquement ; seules les avances rapides autorisées ont actualisé la branche locale. La recette avancée nécessite cette fusion manuelle.

Un socle Flutter existe sur origin/feature/m4-fleet-communication, commit a325f42 : pubspec, analyse, main, EduDriveApi et quatre pages M4. Ces huit fichiers ont été repris ; les pages M4 sont conservées. Les adaptations M4 se limitent aux imports Material compatibles avec le SDK, au formatage, aux accolades et à la capture du messager avant les appels asynchrones. Le transport commun conserve l'upload photo M4 et reçoit l'injection des en-têtes M1 ainsi que les erreurs partagées.

L’initialisation Flutter commune de M3 est désormais la base effective. Ses fichiers iOS, sa métadonnée de projet, ses versions Gradle et son activité Android sont conservés. Identifiant Android : **com.edudrive.edudrive_mobile**. L’activité locale com.edudrive.manager a été déplacée dans la sauvegarde ignorée pour éviter deux activités. Aucune seconde application ni arborescence mobile/mobile n’a été créée.

| Zone partagée | Résolution après la PR #15 |
| --- | --- |
| main.dart et test compteur | Remplacement du seul exemple compteur par la composition M2 et ses tests ; pages M4 conservées |
| pubspec | Nom edudrive_mobile, version 1.0.0+1, cupertino_icons et flutter_lints 6 conservés ; dépendances M2/M4 ajoutées |
| SDK Dart | Minimum >=3.14.0 <4.0.0 au lieu de ^3.14.2 pour le SDK installé ; aucune API utilisée ne nécessite ce correctif supérieur ; analyse et tests rejoués |
| Android | Identifiant, MainActivity et outils du socle conservés ; Internet et HTTP de développement limité au manifeste debug ; signature de livraison à configurer avec M4 |
| iOS et .metadata | Fichiers communs conservés sans modification ; compilation iOS non exécutée sous Windows |
| Modules M2 et M4 | Sources locales métier préservées ; aucune fonctionnalité métier n’existait dans le compteur reçu |

Une dernière avance rapide vers d10e0d1 a reçu les ajouts pédagogie, sans modification Flutter et sans collision locale. Le back-end nouvellement reçu n’a pas été revalidé par la recette mobile du JAR conservé.

M3 reste pilote de la composition finale et M4 de la livraison. Cette réconciliation traite les collisions présentes ; les modifications ultérieures des fichiers partagés doivent toujours être relues avant intégration.

## Architecture et dépendances

- booking/domain et planning/domain : entités et repositories indépendants de Flutter et des bibliothèques HTTP.
- data/models : conversions explicites des DTO Java, UUID en String et instants UTC.
- data/datasources et data/repositories : routes réelles Spring, paramètres et corps JSON exacts.
- domain/usecases : intention de réservation stable et remplacement explicite d'une entrée d'attente.
- presentation : pages, widgets et contrôleurs asynchrones avec protection contre les résultats anciens.
- core : configuration, session M1, annuaire autorisé, réseau, erreurs, thème, navigation, traductions et widgets communs.

Le socle M4 utilise dart:io. Il est réutilisé au lieu d'ajouter Dio. ChangeNotifier et Navigator du SDK couvrent les besoins actuels ; aucun Riverpod, go_router, calendrier externe ou STOMP inutilisé n'est ajouté. Le calendrier est une vue jour/semaine avec cartes accessibles.

| Dépendance directe | Usage |
| --- | --- |
| flutter / flutter_test / integration_test | Application, widgets et essais Android |
| material_ui | Bibliothèque Material officielle requise par le SDK installé ; contient les délégués de traduction natifs |
| intl | Dates et heures FR/AR/EN |
| timezone | Africa/Casablanca, y compris le changement d'heure du Ramadan |
| path_provider | Cache privé pour les fichiers ICS |
| share_plus | Feuille de partage native |
| open_filex | Ouverture du fichier par une application compatible |
| image_picker | Dépendance M4 conservée pour ses photos d'incident |
| cupertino_icons | Dépendance du socle commun conservée |
| flutter_lints | Version 6 du socle commun, règles appliquées |

Les versions résolues sont figées dans pubspec.lock. Flutter testé : 3.50.1 ; Dart : 3.14.0. Le SDK installé a extrait Material vers material_ui ; les imports ont été adaptés selon [la migration officielle](https://pub.dev/packages/material_ui). Aucune mise à niveau du SDK ni modification permanente de Windows.

## Écrans et routes

| Profil autorisé par M1 | Écran | Route |
| --- | --- | --- |
| Tous les comptes connectés | Accueil planning, langue, navigation | / |
| Élève / personnel autorisé | Recherche, durée, date, ressources, recommandations | /booking/new |
| Élève / personnel autorisé | Récapitulatif et confirmation | Route interne après choix |
| Élève, moniteur ou personnel autorisé | Historique sur 30 jours, prochaines leçons, filtres | /booking/lessons |
| Selon le périmètre M1 | Détail, annulation, report, affectation, demande d'arbitrage, absence | /booking/lessons/{id} |
| Selon les permissions | Calendrier personnel ou global, jour/semaine | /planning/calendar |
| Moniteur / personnel autorisé | Disponibilités, indisponibilités, congés et décisions | /planning/periods |
| Secrétaire / administrateur autorisé | Catalogue des types | /booking/types |
| Élève / secrétaire / administrateur autorisé | Reçus de demandes ou arbitrages serveur en attente | /booking/changes |
| Élève / personnel autorisé | Attente et préférences | /planning/waitlist |
| Élève / personnel autorisé | Offres flash, acceptation, publication ou retrait autorisé | /planning/flash |
| Élève, moniteur ou personnel autorisé | Sessions pratiques et inscriptions | /planning/exams |
| Selon le périmètre M1 | Téléchargement, partage et ouverture ICS | /planning/export |

Les routes et les boutons utilisent les permissions M1, jamais le nom affiché ou un rôle sélectionné localement. Les UUID métier ne sont pas saisis manuellement par les utilisateurs. Les sélecteurs utilisent l'annuaire autorisé fourni par M1/M4. Le serveur reste responsable de l'autorisation définitive.

Le parcours principal comporte trois écrans : recherche → récapitulatif → détail de la leçon après réponse positive. Les créneaux conseillés affichent les motifs réels du serveur. La continuité pédagogique, le forfait, le permis, les pénalités, le préavis et la concurrence ne sont pas recalculés dans Flutter.

Le thème Material 3 propose bleu foncé, cartes claires, mode sombre système, navigation adaptée à la largeur et tailles de texte du système. FR, AR avec RTL et EN partagent les mêmes clés. Les statuts comportent un texte et une icône, pas uniquement une couleur.

## Réseau, authentification et ressources

Configuration centrale :

```powershell
# Émulateur Android
flutter run -d emulator-5554 --dart-define=EDUDRIVE_API_URL=http://10.0.2.2:8080

# Téléphone sur le même réseau : remplacer l'adresse par celle du PC
flutter run -d <identifiant-appareil> --dart-define=EDUDRIVE_API_URL=http://192.168.1.50:8080

# Fuseau de l'école, si la configuration commune le fournit
flutter run -d emulator-5554 --dart-define=EDUDRIVE_SCHOOL_ZONE=Africa/Casablanca
```

Le port et l'écoute du serveur doivent rendre l'API accessible depuis le téléphone ; 127.0.0.1 sur le téléphone désigne le téléphone lui-même. L'émulateur Android utilise 10.0.2.2 pour joindre le PC.

HTTP local est autorisé uniquement dans le manifest Android debug. Le manifest principal ne l'autorise pas. En production, AppConfig exige HTTPS et aucune validation TLS n'est désactivée. Aucun jeton n'est enregistré dans un fichier ou une variable de compilation M2.

Le main normal crée une SessionBridge vide : **aucun acteur fictif ni connexion permissive**. En l'absence de M1, l'application affiche la page de connexion commune en attente d'intégration.

M1 doit injecter dans la composition :

```dart
sessions.connect(
  MemberSession(
    actorId: profile.actorId,
    displayName: profile.displayName,
    studentId: profile.studentId,
    instructorId: profile.instructorId,
    permissions: profile.permissions,
  ),
  () async => m1Session.authenticatedHeaders(),
);
```

Ces noms profile et m1Session illustrent les points de raccordement, pas des endpoints inventés. Le fournisseur d'en-têtes est relu pour chaque requête et chaque connexion WebSocket. Le renouvellement d'un jeton reste chez M1. Lors d'une déconnexion, M1 appelle sessions.disconnect() ; la navigation privée, les reçus locaux et le WebSocket sont détruits.

ResourceDirectory est le contrat de lecture M1/M4 pour élèves autorisés, moniteurs, véhicules et résumé de forfait. Aucun endpoint M1 inexistant n'est supposé : M1 fournit désormais des controllers d’administration des élèves et du personnel, intégrés dans develop, mais leur accès est réservé au personnel. Ils ne sont pas transformés en annuaire public pour l’élève. Le raccordement du catalogue mobile autorisé et de la session M1 reste à fournir par la composition commune. Le catalogue absent échoue explicitement ; il n'est pas remplacé par des UUID ou des véhicules fictifs.

## API réellement consommées

Contrats lus : controllers REST et DTO de planning-core dans develop, controllers et modèles de planning-advanced sur sa branche distante, documentation et collections Postman correspondantes. La validation OpenAPI réelle est détaillée dans le rapport de tests.

| Groupe | Contrats |
| --- | --- |
| Catalogue | GET/POST /api/v1/lesson-types ; PUT /api/v1/lesson-types/{id} |
| Créneaux | GET /api/v1/slots ; POST /api/v1/planning/recommendations |
| Leçons et calendriers | GET/POST /api/v1/bookings ; GET /api/v1/lessons/{id} |
| Actions leçon | POST schedule, confirmations, cancellations, reschedules, absences ; PUT assignments |
| Arbitrages | POST /api/v1/lessons/{id}/change-requests ; GET /api/v1/change-requests ; POST decisions |
| Réaffectation assistée | POST /api/v1/planning/lessons/{id}/reassignment-proposals |
| Périodes et congés | POST availabilities/unavailabilities/leave-requests ; GET instructor-periods ; PUT/DELETE instructor-periods/{id} ; POST leave-requests/{id}/decisions |
| Attente | GET/POST /api/v1/planning/waitlist ; POST waitlist/{id}/cancellations |
| Flash | GET/POST /api/v1/planning/flash-slots ; POST claims/cancellations |
| Examens pratiques | GET/POST practical-sessions ; PUT session ; POST cancellations/registrations ; GET registrations ; POST practical-registrations/{id}/cancellations |
| ICS | GET /api/v1/planning/calendar.ics, réponse en octets |

Les vues jour/semaine utilisent la même source autorisée GET /bookings avec start/end et filtres ; elles n'inventent pas de structure de calendrier. Le calendrier global nécessite VIEW_GLOBAL_CALENDAR. Les bornes sont calculées en dates civiles dans le fuseau de l’école, et non par ajout de 24 heures, afin de conserver le bon nombre de jours au changement d’heure. Les fenêtres d'historique utilisent 30 jours d'école pour rester dans la limite API même lors d'un changement d'heure. Le filtre type/statut agit sur les données déjà autorisées.

Les leçons envoient expectedVersion ; les modifications de session envoient version et un objet session. Les commandes avec Idempotency-Key gardent leur clé et leur corps pendant la même intention. Aucune confirmation n'est affichée avant succès serveur. Les boutons sont verrouillés pendant l'envoi. Une version obsolète exige fermeture, actualisation et nouvelle confirmation.

Le socle n'accepte pas de clé de commande pour les créations de type ou de période. En cas de résultat réseau incertain, ces formulaires n'autorisent pas de répétition aveugle : fermer et actualiser la liste. Les formulaires avec clé supportent une nouvelle tentative stable. Les reçus en mémoire ne sont pas conservés après redémarrage de l'application ; aucune soumission n'est rejouée automatiquement.

Les réponses 400/401/403/404/409/422/503 ont des messages compréhensibles. Le contenu SQL, les traces et les messages internes ne sont pas affichés.

## WebSocket et ICS

Canal natif JSON : /ws/planning, pas de STOMP, de SockJS ou de destination de topic. En-têtes authentifiés fournis par M1 ; aucun jeton dans l'URL et aucun X-Actor-Id. Le serveur filtre le périmètre. Le client ne fait qu'invalider ses lectures REST.

Connexion réservée à une session réelle, reprises progressives plafonnées à 30 secondes, dédoublonnage borné des eventId, regroupement des rafraîchissements, relecture REST à la connexion/reconnexion, arrêt en arrière-plan et libération à la destruction. Le code 1008 bloque les reprises jusqu'à rétablissement de la session. L'actualisation manuelle reste disponible.

L'export ICS utilise les octets du serveur sans recréer les événements dans Flutter. Sauvegarde dans le cache privé, partage et ouverture natifs ; message explicite si aucun gestionnaire ne peut ouvrir le fichier. Aucune permission de calendrier ou de stockage partagé n'est demandée. Une importation effective dans Google Calendar ou un autre calendrier dépend de l'application installée et reste une recette sur téléphone.

## Frontières M1 / M3 / M4

- M1 : connexion, jeton, identité, permissions, annuaire des personnes et forfaits.
- M3 : QR, GPS, pédagogie, début/fin de séance, QCM, résultats et calcul du score d'examen. Le callback onLessonSession(context, lessonId) est le lien de navigation ; M2 ne crée pas ces écrans.
- M4 : véhicules, notifications push/email et dashboard. Les écrans M4 repris restent disponibles dans leur classe EduDriveApp d'origine pour la composition commune par M3 ; ils ne sont pas dupliqués dans le planning.
- M2 : réservations, affectations, calendriers, disponibilité, attente, flash et planification des ressources d'examen.

## Limites imposées par les contrats actuels

1. L'API ne liste les arbitrages en attente que pour le secrétaire. L'élève voit les reçus réellement reçus pendant sa session, avec une mention explicite, puis consulte la leçon pour son état courant. Aucun historique de décision persistant n'est inventé.
2. Il n'existe pas de PUT d'attente. Modifier les préférences est un **retrait puis une réinscription**, confirmé avec avertissement de perte d'ancienneté. Les deux clés restent stables en cas d'échec entre les étapes ; ce n'est pas une transaction serveur unique.
3. Aucun refus flash individuel n'est disponible. « Masquer pour cette session » est local et ne retire pas l'attente. Il ne prétend pas enregistrer un refus sur le serveur.
4. GET flash-slots renvoie l'expiration globale de l'offre, pas la fin de la cohorte individuelle. Le client la présente comme une clôture maximale et prévient que l'invitation peut finir avant. Si invitationExpiresAt est ajouté au contrat, le modèle sait le lire ; sinon seule la confirmation serveur fait foi.
5. Les sessions d'examen visibles par un élève sont celles de ses inscriptions. Le catalogue public des sessions ouvertes n'existe pas. Les places restantes sont calculées uniquement lorsque l'utilisateur peut consulter toutes les inscriptions ; l'élève voit la capacité, jamais un faux nombre de places libres.
6. Les noms détaillés et le résumé de forfait dépendent des lectures M1/M4. Les protections 503 sont conservées.
7. La production et les tests d'interface n'ont pas de fournisseur pédagogique ou de réservation permissif commun. Le seul mode démonstration est hors de lib/, explicitement marqué et bloqué en release.

Aucun contrat REST n'a été modifié dans ce travail Flutter. Ces écarts sont des demandes d'évolution ciblées à coordonner avec les propriétaires, pas des opérations simulées présentées comme persistées.

## Lancement des essais et démonstration isolée

```powershell
Set-Location 'C:\Users\USER\Desktop\edudrive-equipe\mobile'
flutter doctor -v
flutter pub get
dart format lib test integration_test
flutter analyze
flutter test
flutter build apk --debug

# Démonstration, API simulée dans test/, bannière obligatoire
flutter run -d emulator-5554 -t test/support/demo_app.dart
flutter run -d emulator-5554 -t test/support/demo_app.dart --dart-define=EDUDRIVE_DEMO_ROLE=instructor
flutter run -d emulator-5554 -t test/support/demo_app.dart --dart-define=EDUDRIVE_DEMO_ROLE=staff
```

Le main normal n'importe jamais planning_fixtures.dart. L'entrée demo_app.dart refuse kReleaseMode. Les simulations n'enregistrent rien dans PostgreSQL et ne doivent pas être présentées comme une réservation réelle.

Voir [le rapport de validation](planning-mobile-validation.md) pour les résultats réellement observés, [le manifeste des fichiers](planning-mobile-files.md) et les limites de recette.
