# Fichiers de la contribution Flutter M2

Branche feature/planning-mobile, base actualisée à **d10e0d1** ; PR #15 Flutter reçue à b637015, puis ajouts pédagogie sans modification mobile. Les fichiers M1 et ceux du socle déjà intégrés dans develop ne sont pas énumérés comme créations M2. Les fichiers .gitkeep mobiles préexistants sont conservés. Les artefacts build, caches, sauvegardes, secrets et journaux sont ignorés.

## Documentation et configuration

- [README.md](../../README.md)
- [docs/mobile/planning-mobile-files.md](../../docs/mobile/planning-mobile-files.md)
- [docs/mobile/planning-mobile-validation.md](../../docs/mobile/planning-mobile-validation.md)
- [docs/mobile/planning-mobile.md](../../docs/mobile/planning-mobile.md)
- [docs/mobile/screenshots/normal-entry.png](../../docs/mobile/screenshots/normal-entry.png)
- [docs/mobile/screenshots/student-demo.png](../../docs/mobile/screenshots/student-demo.png)
- [mobile/README.md](../../mobile/README.md)
- [mobile/analysis_options.yaml](../../mobile/analysis_options.yaml)
- [mobile/pubspec.lock](../../mobile/pubspec.lock)
- [mobile/pubspec.yaml](../../mobile/pubspec.yaml)

## Adaptations Android

- [mobile/android/app/build.gradle.kts](../../mobile/android/app/build.gradle.kts)
- [mobile/android/app/src/debug/AndroidManifest.xml](../../mobile/android/app/src/debug/AndroidManifest.xml)
- [mobile/android/app/src/main/AndroidManifest.xml](../../mobile/android/app/src/main/AndroidManifest.xml)
- [mobile/android/app/src/main/res/drawable/edudrive_icon.xml](../../mobile/android/app/src/main/res/drawable/edudrive_icon.xml)
- [mobile/android/app/src/main/res/mipmap-anydpi/ic_launcher.xml](../../mobile/android/app/src/main/res/mipmap-anydpi/ic_launcher.xml)

## Socle commun et composition

- [mobile/lib/core/api_client.dart](../../mobile/lib/core/api_client.dart)
- [mobile/lib/core/config/app_config.dart](../../mobile/lib/core/config/app_config.dart)
- [mobile/lib/core/config/m2_dependencies.dart](../../mobile/lib/core/config/m2_dependencies.dart)
- [mobile/lib/core/config/resource_directory.dart](../../mobile/lib/core/config/resource_directory.dart)
- [mobile/lib/core/config/school_time.dart](../../mobile/lib/core/config/school_time.dart)
- [mobile/lib/core/config/session_bridge.dart](../../mobile/lib/core/config/session_bridge.dart)
- [mobile/lib/core/errors/api_failure.dart](../../mobile/lib/core/errors/api_failure.dart)
- [mobile/lib/core/localization/app_strings.dart](../../mobile/lib/core/localization/app_strings.dart)
- [mobile/lib/core/network/api_transport.dart](../../mobile/lib/core/network/api_transport.dart)
- [mobile/lib/core/network/logical_command.dart](../../mobile/lib/core/network/logical_command.dart)
- [mobile/lib/core/routing/planning_routes.dart](../../mobile/lib/core/routing/planning_routes.dart)
- [mobile/lib/core/theme/app_theme.dart](../../mobile/lib/core/theme/app_theme.dart)
- [mobile/lib/core/widgets/async_panel.dart](../../mobile/lib/core/widgets/async_panel.dart)
- [mobile/lib/core/widgets/command_dialog.dart](../../mobile/lib/core/widgets/command_dialog.dart)
- [mobile/lib/core/widgets/resource_fields.dart](../../mobile/lib/core/widgets/resource_fields.dart)
- [mobile/lib/main.dart](../../mobile/lib/main.dart)
- [mobile/lib/planning_app.dart](../../mobile/lib/planning_app.dart)

## Réservation M2

- [mobile/lib/features/booking/data/datasources/booking_remote.dart](../../mobile/lib/features/booking/data/datasources/booking_remote.dart)
- [mobile/lib/features/booking/data/models/booking_json.dart](../../mobile/lib/features/booking/data/models/booking_json.dart)
- [mobile/lib/features/booking/data/repositories/http_booking_repository.dart](../../mobile/lib/features/booking/data/repositories/http_booking_repository.dart)
- [mobile/lib/features/booking/domain/entities/booking_drafts.dart](../../mobile/lib/features/booking/domain/entities/booking_drafts.dart)
- [mobile/lib/features/booking/domain/entities/booking_models.dart](../../mobile/lib/features/booking/domain/entities/booking_models.dart)
- [mobile/lib/features/booking/domain/repositories/booking_repository.dart](../../mobile/lib/features/booking/domain/repositories/booking_repository.dart)
- [mobile/lib/features/booking/domain/usecases/reserve_lesson.dart](../../mobile/lib/features/booking/domain/usecases/reserve_lesson.dart)
- [mobile/lib/features/booking/presentation/pages/booking_list_page.dart](../../mobile/lib/features/booking/presentation/pages/booking_list_page.dart)
- [mobile/lib/features/booking/presentation/pages/booking_review_page.dart](../../mobile/lib/features/booking/presentation/pages/booking_review_page.dart)
- [mobile/lib/features/booking/presentation/pages/booking_search_page.dart](../../mobile/lib/features/booking/presentation/pages/booking_search_page.dart)
- [mobile/lib/features/booking/presentation/pages/change_requests_page.dart](../../mobile/lib/features/booking/presentation/pages/change_requests_page.dart)
- [mobile/lib/features/booking/presentation/pages/lesson_detail_page.dart](../../mobile/lib/features/booking/presentation/pages/lesson_detail_page.dart)
- [mobile/lib/features/booking/presentation/pages/lesson_types_page.dart](../../mobile/lib/features/booking/presentation/pages/lesson_types_page.dart)
- [mobile/lib/features/booking/presentation/state/async_controller.dart](../../mobile/lib/features/booking/presentation/state/async_controller.dart)
- [mobile/lib/features/booking/presentation/widgets/lesson_card.dart](../../mobile/lib/features/booking/presentation/widgets/lesson_card.dart)

## Planification M2

- [mobile/lib/features/planning/data/datasources/native_calendar_files.dart](../../mobile/lib/features/planning/data/datasources/native_calendar_files.dart)
- [mobile/lib/features/planning/data/datasources/planning_remote.dart](../../mobile/lib/features/planning/data/datasources/planning_remote.dart)
- [mobile/lib/features/planning/data/datasources/planning_socket.dart](../../mobile/lib/features/planning/data/datasources/planning_socket.dart)
- [mobile/lib/features/planning/data/models/planning_json.dart](../../mobile/lib/features/planning/data/models/planning_json.dart)
- [mobile/lib/features/planning/data/repositories/http_planning_repository.dart](../../mobile/lib/features/planning/data/repositories/http_planning_repository.dart)
- [mobile/lib/features/planning/domain/entities/planning_drafts.dart](../../mobile/lib/features/planning/domain/entities/planning_drafts.dart)
- [mobile/lib/features/planning/domain/entities/planning_models.dart](../../mobile/lib/features/planning/domain/entities/planning_models.dart)
- [mobile/lib/features/planning/domain/repositories/calendar_file.dart](../../mobile/lib/features/planning/domain/repositories/calendar_file.dart)
- [mobile/lib/features/planning/domain/repositories/planning_repository.dart](../../mobile/lib/features/planning/domain/repositories/planning_repository.dart)
- [mobile/lib/features/planning/domain/usecases/replace_wait_entry.dart](../../mobile/lib/features/planning/domain/usecases/replace_wait_entry.dart)
- [mobile/lib/features/planning/presentation/pages/calendar_export_page.dart](../../mobile/lib/features/planning/presentation/pages/calendar_export_page.dart)
- [mobile/lib/features/planning/presentation/pages/flash_offers_page.dart](../../mobile/lib/features/planning/presentation/pages/flash_offers_page.dart)
- [mobile/lib/features/planning/presentation/pages/instructor_periods_page.dart](../../mobile/lib/features/planning/presentation/pages/instructor_periods_page.dart)
- [mobile/lib/features/planning/presentation/pages/practical_exams_page.dart](../../mobile/lib/features/planning/presentation/pages/practical_exams_page.dart)
- [mobile/lib/features/planning/presentation/pages/waitlist_page.dart](../../mobile/lib/features/planning/presentation/pages/waitlist_page.dart)
- [mobile/lib/features/planning/presentation/state/planning_state.dart](../../mobile/lib/features/planning/presentation/state/planning_state.dart)
- [mobile/lib/features/planning/presentation/widgets/planning_home.dart](../../mobile/lib/features/planning/presentation/widgets/planning_home.dart)

## Pages M4 préservées

- [mobile/lib/features/communication/presentation/pages/communication_page.dart](../../mobile/lib/features/communication/presentation/pages/communication_page.dart)
- [mobile/lib/features/dashboard/presentation/pages/dashboard_page.dart](../../mobile/lib/features/dashboard/presentation/pages/dashboard_page.dart)
- [mobile/lib/features/fleet/presentation/pages/fleet_page.dart](../../mobile/lib/features/fleet/presentation/pages/fleet_page.dart)
- [mobile/lib/features/notifications/presentation/pages/notifications_page.dart](../../mobile/lib/features/notifications/presentation/pages/notifications_page.dart)

## Tests et démonstration explicitement simulée

- [mobile/integration_test/planning_app_test.dart](../../mobile/integration_test/planning_app_test.dart)
- [mobile/test/api_transport_test.dart](../../mobile/test/api_transport_test.dart)
- [mobile/test/core_state_test.dart](../../mobile/test/core_state_test.dart)
- [mobile/test/features/booking/booking_widgets_test.dart](../../mobile/test/features/booking/booking_widgets_test.dart)
- [mobile/test/features/booking/models_and_repository_test.dart](../../mobile/test/features/booking/models_and_repository_test.dart)
- [mobile/test/features/planning/planning_contract_test.dart](../../mobile/test/features/planning/planning_contract_test.dart)
- [mobile/test/features/planning/planning_widgets_test.dart](../../mobile/test/features/planning/planning_widgets_test.dart)
- [mobile/test/features/planning/realtime_test.dart](../../mobile/test/features/planning/realtime_test.dart)
- [mobile/test/support/demo_app.dart](../../mobile/test/support/demo_app.dart)
- [mobile/test/support/planning_fixtures.dart](../../mobile/test/support/planning_fixtures.dart)
- [mobile/test/widget_test.dart](../../mobile/test/widget_test.dart)

Le socle iOS, .metadata et MainActivity avec l’identifiant com.edudrive.edudrive_mobile proviennent de develop et restent inchangés. Les collisions locales ont été sauvegardées avant avance rapide dans backend/target/mobile-before-init-merge-20261218, puis réconciliées ; ce dossier ne doit pas être publié.
