
# Validation Flutter M2 — 18 décembre 2026

## Résultats observés

| Vérification | Résultat réel |
| --- | --- |
| dart format lib test integration_test | Exécuté |
| flutter analyze | **No issues found** |
| flutter test | **93 tests réussis, aucun échec** |
| flutter build apk --debug | **Réussi** ; dernier assemblage **61,0 s**, APK normal conservé séparément des entrées de test |
| Tests instrumentés Pixel_8 | **7 scénarios réussis** |
| ICS natif après retrait des permissions médias | **1 scénario ciblé rejoué, réussi** |
| Réservation automatisée sur émulateur, API simulée | **8 415 ms**, trois écrans |
| OpenAPI du JAR avancé conservé | HTTP 200 ; **32 chemins consommés présents** |
| API réelle sans fournisseur M1 dans ce JAR | Refus HTTP 503 PROVIDER_UNAVAILABLE confirmé |
| Téléphone physique | Aucun essai exécuté |
| Import effectif dans un calendrier externe | Non exécuté |

Environnement utilisé : Windows, Flutter 3.50.1, Dart 3.14.0, Java 17.0.21.1, Gradle 9.5.0, Android SDK 36.1 et émulateur Pixel_8 (sdk_gphone64_x86_64). Les plateformes 34/35 et CMake 3.22.1 nécessaires aux plugins ont été installés automatiquement lors du premier assemblage. Aucune configuration Windows permanente n'a été modifiée. L'absence de Visual Studio signalée par doctor concerne Windows desktop, pas cette construction Android.

## Réconciliation avec l’initialisation Flutter fusionnée

La PR #15 ajoutait un compteur Android/iOS, sans authentification ou fonctionnalités métier. Avant le pull, **26 fichiers locaux recoupés ont été sauvegardés et leurs copies vérifiées en SHA-256** dans backend/target/mobile-before-init-merge-20261218 (ignoré). Après avance rapide, la composition M2, les dépendances et les tests ont été réappliqués au socle commun ; l’ancienne activité locale com.edudrive.manager a été sauvegardée hors des sources. Les fichiers iOS et l’activité officielle restent ceux de develop. Une dernière avance rapide a reçu les ajouts pédagogie à d10e0d1, sans modification Flutter. Ce nouveau back-end n’a pas fait l’objet d’une validation Maven dans cette recette mobile. L’analyse et les 93 tests ont été rejoués avec les nouvelles règles. Aucun marqueur de conflit ou import de fixture dans lib/ n’a été trouvé.

## Tests unitaires et widgets — 93

- DTO JSON réels : sept états de leçon, statut inconnu, données facultatives, instants UTC, offset obligatoire, versions et recommandations.
- Repositories : routes, paramètres, en-têtes, corps de réservation, affectation PUT, arbitrages, périodes, attente, sessions, inscriptions et octets ICS.
- HTTP local réel : authentification injectée, JSON, téléchargement, erreur 503, réponse invalide et timeout.
- Commandes : clé UUID, corps figé, nouvelle tentative après réponse perdue et un seul enregistrement simulé.
- État : recherches concurrentes, résultat ancien écarté, destruction d'un widget et récupération après erreur.
- Confidentialité : périmètre élève, refus des routes secrétaire, permissions explicites, déconnexion M1 supprimant la navigation privée.
- UI : réservation, annulation, conflit de version, attente et avertissement de réinscription, flash expiré, consentement, refus après attribution, masquage local, congé moniteur, catalogue secrétaire et places d'examen.
- Langues et accessibilité : dictionnaires FR/AR/EN cohérents, RTL, texte agrandi, thème sombre système.
- WebSocket simulé : en-têtes, connexion, dédoublonnage, invalidation, trame incorrecte, reconnexion progressive, arrêt et code 1008.
- Calendrier de Casablanca : offset variable du Ramadan, semaine civile de 169 heures et journée civile de 23 heures.

Ces tests d'interface utilisent des fixtures dans test/ ; ils ne réalisent pas de réservation PostgreSQL.

## Scénarios Android instrumentés — 7

Rejoués après intégration de la PR #15 sur com.edudrive.edudrive_mobile, avec la commande flutter test integration_test/planning_app_test.dart -d emulator-5554 et l'URL du serveur de contrat en dart-define.

1. Recherche, choix du créneau, récapitulatif, confirmation et détail élève, avec API simulée : 8,415 s après ouverture de l'accueil.
2. Consultation du calendrier et de l'attente avec données simulées.
3. Consultation des périodes du moniteur avec filtre instructorId.
4. Consultation secrétaire des sessions et des places provenant des inscriptions autorisées.
5. Arabe RTL et refus d'une route de gestion pour un élève.
6. Écriture réelle d’un fichier ICS dans le cache privé via le plugin Android, relecture et suppression du seul fichier temporaire créé. Ce scénario a également été rejoué seul avec le manifeste sans permissions médias : réussi en environ 3 secondes de scénario.
7. Appels réels depuis Android vers Spring Boot : OpenAPI disponible et refus 503 sans fournisseur M1.

Le rapport Flutter indique **All tests passed** après environ 26 secondes de scénarios. La mesure de réservation est une mesure automatisée sur émulateur avec API simulée ; elle ne constitue pas une mesure humaine ou une garantie de latence de l'API réelle.

## Distinguer les connexions réelles et simulées

Le test Spring Boot emploie le JAR avancé produit lors de la validation précédente, dont les contrats correspondent à feature/planning-advanced (9c47246). Il est exécuté sur la base isolée **edudrive_mobile_contract_test**, sans faux fournisseur dans l'application. L'absence de M1 dans cet artefact explique son 503. Ce test ne prétend pas valider l'intégration M1 désormais présente dans les sources de develop.

Le contrôle OpenAPI côté PC a également vérifié les 32 chemins consommés et les refus 503 pour types, attente et ICS. Ces appels sont réels ; aucune réservation positive intégrée n'a été déclarée réussie.

Le mode de démonstration porte une bannière visible. Son entrée est test/support/demo_app.dart ; le main normal n'importe ni ses données ni ses identités. Cette entrée est bloquée en release.

## APK et preuves

APK Android **normal**, sans annuaire ou compte fictif :

- mobile/build/validation/edudrive-manager-debug.apk
- mobile/build/app/outputs/flutter-apk/app-debug.apk après rétablissement de l'entrée normale

Le contrôle du manifeste final retire les permissions globales de stockage et médias héritées de open_filex : les fichiers ICS utilisent le cache privé et un FileProvider. La permission Internet est conservée. L’APK final a été réassemblé et installé après cette correction ; aapt confirme l’absence de READ_EXTERNAL_STORAGE et READ_MEDIA_*. La permission interne du récepteur Android reste présente.

Empreinte SHA-256 de l’APK normal final (193 755 519 octets) :

```text
BE8FD5B1484ACF071E8D14267099F687EC038B5012601F31B7AE664649EC7620
```

Les APK, journaux et caches restent ignorés par Git. Le manifeste détaillé des sources est dans [planning-mobile-files.md](planning-mobile-files.md).

Capture de l’accueil sur l’émulateur, avec données explicitement simulées (obtenue avant harmonisation de l’identifiant Android ; les mêmes widgets ont été revalidés ensuite) :

![Accueil de démonstration sur Pixel_8](screenshots/student-demo.png)

Accueil de l’APK normal après harmonisation avec la PR #15, sans session ou données fictives :

![Entrée normale Android](screenshots/normal-entry.png)

## Limites et raccordements restants

- Le back-end avancé est publié mais non fusionné dans develop. M1 puis le socle Flutter de la PR #15 ont été reçus par avance rapide vers b637015, puis les ajouts pédagogie vers d10e0d1 ; aucune fusion de Pull Request n’a été effectuée par l’agent.
- La session Flutter et les annuaires autorisés M1/M4 doivent être branchés via SessionBridge et ResourceDirectory. M1 possède maintenant des endpoints d'administration ; ils ne sont pas supposés accessibles à l'élève.
- Le socle chore/init-flutter fusionné est réutilisé : identifiant Android com.edudrive.edudrive_mobile, fichiers iOS et .metadata conservés. Les dépendances M2/M4 complètent le pubspec commun, avec flutter_lints 6. Le minimum Dart est ramené à >=3.14.0 <4.0.0 pour le SDK installé et testé. La composition finale de tous les modules reste coordonnée avec M3.
- M3 garde pédagogie, score, résultats, QR et GPS. M4 garde flotte, notifications et dashboard.
- Pas d'historique persistant des arbitrages accessible à l'élève, ni de refus flash individuel, ni de mise à jour atomique des préférences d'attente dans les contrats actuels. L'interface affiche ces limites explicitement.
- L'expiration individuelle d'une cohorte flash n'est pas renvoyée actuellement ; seule la limite globale est présentée comme telle.
- Le parcours réel avec comptes M1, flotte M4 et préparation M3 reste une recette d'équipe après intégration.
- L'ouverture/import dans Google Calendar, le partage via une application tierce, le lecteur d'écran sur téléphone et la recette sur appareil physique restent à vérifier. Les boutons et le traitement d'absence d'application sont testés avec doubles de test ; seule l'écriture native ICS a été effectivement exercée.
- Aucun Flutter iOS ou Windows build n'a été déclaré validé. Aucun UML n'a été créé.

## Démarrage

Depuis mobile/ :

```powershell
# Écrans immédiatement explorables avec bannière et API simulée
flutter run -d emulator-5554 -t test/support/demo_app.dart

# Autres profils simulés, uniquement depuis cette entrée de test
flutter run -d emulator-5554 -t test/support/demo_app.dart --dart-define=EDUDRIVE_DEMO_ROLE=instructor
flutter run -d emulator-5554 -t test/support/demo_app.dart --dart-define=EDUDRIVE_DEMO_ROLE=staff

# Entrée normale, après raccordement de la connexion et de l'annuaire communs
flutter run -d emulator-5554 --dart-define=EDUDRIVE_API_URL=http://10.0.2.2:8080
```

La validation a utilisé une instance Pixel_8 sans fenêtre, arrêtée après vérification pour permettre une relance visible.

Si l’émulateur n’est pas démarré : flutter emulators --launch Pixel_8, puis flutter devices. Sur un téléphone, utiliser son identifiant et l'adresse réseau accessible du serveur.

## Publication manuelle

```powershell
Set-Location 'C:\Users\USER\Desktop\edudrive-equipe'
git status
git add .gitignore README.md mobile docs/mobile
git --no-pager diff --cached --stat
git commit -m "feat(mobile): ajouter reservation et planning M2"
git push -u origin feature/planning-mobile
```

Créer ensuite la [Pull Request mobile vers develop](https://github.com/edudrive-team/edudrive-manager/compare/develop...feature/planning-mobile?expand=1). La [contribution back-end avancée](https://github.com/edudrive-team/edudrive-manager/compare/develop...feature/planning-advanced?expand=1) et la composition Flutter commune doivent être intégrées et revues avec l'équipe.

Aucun commit, push ou Pull Request n'a été exécuté automatiquement.
