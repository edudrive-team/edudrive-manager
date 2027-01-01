# Refonte mobile EduDrive

La branche locale `feature/flutter-ui-ux` part de `develop` à `a9dfc29`, qui inclut les PR #29 et #30 et les compléments M3. Les références locales ont avancé jusqu’à ce commit. Les cinq fichiers de présentation qui se chevauchaient avec le dernier lot ont été repris depuis le code intégré pour préserver les nouveaux droits et les tests M1.

## Choix de structure

- `planning_app.dart` conserve la composition, l’observation du cycle de vie et le renouvellement des dépendances à chaque session. Il délègue désormais le menu et les onglets à `RoleShell`.
- `role_shell.dart` présente les cinq destinations propres à chaque profil sur téléphone et une barre latérale sur écran large. Les liens historiques M1 et M2 utilisent leurs gardes existantes. Le shell transmet les permissions M1 de la session à la garde de route. Les rubriques Dossiers et Forfaits disparaissent si le droit correspondant est retiré.
- `workspace_pages.dart` contient les groupes de liens et l’accès au compte. Les écrans intégrés du profil, du personnel, des offres, des rôles, des paramètres, des forfaits et du résultat pratique sont réutilisés.
- `app_theme.dart` définit la palette, la typographie, les cibles tactiles, l’apparence des cartes et des champs. `app_components.dart` regroupe les surfaces et états partagés. Les boutons et confirmations reposent sur Material.
- `workspace_strings.dart` complète les traductions françaises, anglaises et arabes. Les identifiants réseau et les noms provenant du serveur conservent leur contenu.
- Chaque accueil utilise les dépôts ou routes existants. Aucun chiffre métier ne vient d’une maquette.

## Fichiers et responsabilités

| Groupe | Fichiers principaux | Évolution |
|---|---|---|
| Composition | `mobile/lib/planning_app.dart`, `core/workspace/role_shell.dart`, `core/workspace/workspace_pages.dart` | Navigation par rôle, sous-menus et raccourcis authentifiés |
| Design commun | `core/theme/app_theme.dart`, `core/widgets/app_components.dart`, `core/widgets/async_panel.dart`, `core/localization/app_strings.dart`, `core/localization/workspace_strings.dart` | Palette, échelles, cartes, champs, chargement et traduction |
| M1 | `auth/presentation/widgets/auth_form.dart`, `auth/presentation/pages/login_page.dart`, `administration/presentation/pages/student_list_page.dart`, `packages/presentation/widgets/package_summary.dart` | Cadre de connexion et de récupération, dossiers et lecture du forfait |
| M2 | `planning/presentation/widgets/planning_home.dart`, `booking/presentation/pages/booking_list_page.dart`, `booking/presentation/pages/lesson_detail_page.dart`, `booking/presentation/widgets/lesson_card.dart` | Accueils réels, calendrier groupé, filtres, statuts et lien vers la séance |
| M3 | `pedagogy/presentation/pages/my_sessions_page.dart`, `session_page.dart`, `learning_book_page.dart`, `exams/presentation/pages/mock_exam_page.dart`, `readiness_page.dart` | Présence, déroulement, suivi, livret, préparation et examen blanc |
| M4 | `communication/presentation/pages/communication_page.dart`, `fleet/presentation/pages/fleet_page.dart`, `dashboard/presentation/pages/dashboard_page.dart` | Conversations contextualisées, boîte de réception, filtres de flotte, périodes et indicateurs |
| Ressource | `mobile/assets/edudrive-sign-in.png`, `mobile/pubspec.yaml` | Visuel original de connexion dans l’APK |
| Tests | `mobile/test/m1_wiring_test.dart`, `mobile/integration_test/m2_session_test.dart` | Vérification des onglets selon le rôle et de la déconnexion depuis le profil |

Les parcours, destinations et règles d’accès sont documentés dans la [cartographie](cartographie.md).

## Validation et limites

`flutter analyze --no-pub` ne signale aucun problème et la suite `flutter test` compte 499 tests réussis. Elle couvre notamment les sessions, les permissions de navigation, les formulaires, l’accessibilité, le texte agrandi et l’affichage RTL.

Les 7 scénarios de `integration_test/planning_app_test.dart` sont passés sur l’émulateur Android. Cinq utilisent des réponses simulées. Le parcours de réservation simulé a pris 8,8 secondes. Un scénario vérifie l’écriture native d’un fichier ICS et un scénario vérifie le refus HTTP 401 de Spring Boot sans session M1. La compilation de l’APK debug a abouti après le dernier ajustement visuel.

L’APK de démonstration utilise l’API Spring Boot locale sur le port 8081 et la base PostgreSQL déjà peuplée. Sur Android, les contrôles ont couvert l’écran de connexion, les accueils des quatre rôles, le livret, les notifications et l’ouverture du formulaire de réservation de l’élève, les séances du moniteur, les dossiers et forfaits du secrétariat, ainsi que la flotte et les rapports. Le contrôle de l’accueil élève a conduit à préciser le libellé du solde, affiché en minutes. La recette visuelle porte sur le téléphone émulé. Le rendu iOS reste à vérifier.

L’instance de démonstration expose une version antérieure des contrats M1. Les fonctions telles que Google OAuth et l’activation biométrique sont conservées dans le client. Leur validation avec l’API et le matériel cibles reste nécessaire. Les contrôles sur les données de démonstration couvrent la consultation et le changement de compte. Les écritures métier réelles restent à vérifier sur une base de recette dédiée.

Les noms des élèves du moniteur s’affichent lorsque les données autorisées les fournissent. À défaut, la liste affiche une référence issue de la leçon. Une conversation existante permet de répondre au correspondant déterminé par son historique. Le formulaire générique reste accessible dans les autres cas. Les traductions supplémentaires couvrent les écrans repris. Quelques écrans secondaires M3 existants contiennent encore des libellés français.

Pour lancer l’APK de démonstration sur Android lorsque l’API locale est déjà en service, effectuer `adb reverse tcp:8081 tcp:8081` sur le périphérique choisi. La planche `avant-apres-android.png`, les captures originales et `edudrive-ux-debug.apk` se trouvent dans `mobile/build/ux-proof`. Les résultats sont consignés dans `mobile/build/ux-analyze.log`, `mobile/build/ux-tests-final-source.log`, `mobile/build/ux-android-tests.log` et `mobile/build/ux-apk-final.log`.
