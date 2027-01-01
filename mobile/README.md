# EduDrive Manager — application mobile commune

Socle Flutter Android/iOS de develop (PR #15) avec les composants M4 préservés ; modules de réservation et de planification M2 dans lib/features/booking et lib/features/planning. Android : com.edudrive.edudrive_mobile.

La [documentation M2](../docs/mobile/planning-mobile.md) décrit les écrans, routes, dépendances, contrats et commandes. Le [rapport de validation](../docs/mobile/planning-mobile-validation.md) distingue tests simulés, API réelle et essais Android.

```powershell
flutter pub get
flutter analyze
flutter test
flutter run --dart-define=EDUDRIVE_API_URL=http://10.0.2.2:8080
```

Pour afficher « Continuer avec Google », ajouter `--dart-define=GOOGLE_SERVER_CLIENT_ID=428672049157-pq74161vop4faho3l27hgvhdq9qr7466.apps.googleusercontent.com` ; client Android, utilisateurs test et commande `flutter build apk` complète : voir [Configurer Google OAuth](../README.md#configurer-google-oauth).

Le main normal attend la session authentifiée M1 et l'annuaire réel M1/M4. Le client ne crée pas de faux compte. Pour parcourir les écrans avec des données simulées identifiées, utiliser l'entrée test/support/demo_app.dart comme expliqué dans la documentation ; elle est bloquée en release.

Les pages de flotte, notifications, communication et dashboard M4 sont préservées. La composition globale et la navigation des autres membres restent coordonnées par M3.

Actualisation du 18 décembre : M1 et chore/init-flutter sont intégrés depuis develop (b637015), puis les ajouts pédagogie sans modification mobile (d10e0d1). Les dépendances et fichiers partagés ont été réconciliés, les fichiers iOS conservés et le main compteur remplacé par la composition M2. Dart >=3.14.0 est accepté pour le SDK installé et les tests sont rejoués. La composition finale des modules reste coordonnée avec M3. Le back-end avancé reste à fusionner.
