# EduDrive Manager — application mobile

Projet Flutter (Android, iOS) initialisé avec `flutter create`, sans bibliothèque supplémentaire.

- Arborescence : voir `REPARTITION.md` §3 (`lib/core/…`, `lib/features/<fonctionnalité>/{presentation,domain,data}`).
- Gestion d'état, routage et composition des dépendances : à décider par l'équipe (pilote : M3, `REPARTITION.md` §7).
- API : back-end Spring Boot, `/api/v1`, documentation sur `/swagger-ui.html`.

```bash
cd mobile
flutter pub get
flutter analyze
flutter test
flutter run
```
