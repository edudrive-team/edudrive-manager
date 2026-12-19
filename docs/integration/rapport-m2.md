# Intégration M2 — 19 décembre

La branche integration/m2-final part de develop 2ef453b. La PR mobile #16 est fusionnée. Planning-advanced et auth-admin-mobile restent séparées. La PR M4 #14 est ouverte. Auth-admin-security et pedagogy-suivi-examens sont intégrées.

La copie backend/target/m2-integration-final réunit develop et planning-advanced avec Security, JWT et WebSocket. Maven verify y a exécuté 468 tests et rencontré 318 erreurs lors du démarrage Spring. AssessmentService attend AssessmentRepositoryPort, absent. PedagogyConfig fournit aussi une Clock supplémentaire à coordonner. La copie backend/target/m2-integration-pair exclut le code pédagogie pour isoler les autres modules. Avec les pools limités, 470 tests réussissent. Les tests de réservation utilisent StudentAccessAdapter et PackageLedgerAdapter réels et une flotte de test. Ils vérifient retenue, restitution, concurrence, reprise de commande et transactions. Le patch m2-backend.patch prépare les modifications et tests backend sur planning-advanced après synchronisation avec develop. Les tests historiques WebSocket utilisent un principal de test et un jeton vérifié.

Sur la base neuve, Flyway a validé 14 migrations dans l'ordre M2 core, M2 avancé, puis M1. Les bases edudrive_test et edudrive_mobile_contract_test ont core et les deux migrations avancées. La base edudrive n'a que core. Avant intervention sur une autre base, sauvegarder et restaurer une copie, comparer son historique Flyway, les checksums et les dépendances SQL. Si M1 est déjà installé et les migrations M2 avancées anciennes manquent, tester une migration out-of-order explicitement sur la copie avec validation activée, puis contrôler les données et la compatibilité avant intervention sur la base cible. Ne pas modifier une migration appliquée ou utiliser repair pour masquer des divergences.

M1 fournit le transport de renouvellement, la session en mémoire et les API de forfait. Le stockage persistant sécurisé et l'activation TOTP initiale restent à compléter avec M1. Il manque une API de moniteurs autorisée pour les élèves. M4 doit fournir un catalogue de véhicules autorisé et un adaptateur FleetEligibility vérifiant catégorie, état et dates. Le contrat HTTP actuel accepte une date sans catégorie. M3 doit fournir les ports de persistance et ExamReadiness. Les pages M4 existantes sont conservées avec un accès équipe pour les rôles administrateur et secrétaire. La réconciliation avec la PR M4 reste à revoir avec son auteur.

Pour intégrer planning-advanced, publier ou sauvegarder les modifications locales, créer une branche depuis planning-advanced puis fusionner develop manuellement. Conserver Security, JWT et WebSocket. Résoudre README et pom.xml ensemble puis vérifier git apply --check docs/integration/m2-backend.patch avant application. Aucun merge, commit ou push automatique.

- M1 : finaliser connexion, activation TOTP et stockage sécurisé, fournir un catalogue moniteurs autorisé.
- M2 : revoir le patch, intégrer planning-advanced, valider les parcours complets et les migrations sur copie.
- M3 : fournir les implémentations de ses ports Spring et ExamReadiness, vérifier la configuration Clock.
- M4 : fournir FleetEligibility et les API autorisées de véhicules, harmoniser les pages et permissions.

Les journaux complets restent sous backend/target et mobile/build/validation, ignorés par Git. La recette Android finale est dans android-integrated.log.

## Résultats Android et Flutter

Flutter analyze sans remarque après correction. Flutter test : 125 tests réussis. APK debug construit avant le dernier changement de forme du code. Android : 8 scénarios réussis le 19 décembre. Six parcours d’interface utilisent des données simulées. L’appel anonyme réel est refusé. Le dernier scénario utilise un compte de démonstration M1 et le serveur M1/M2 avec PostgreSQL : connexion, consultation forfait et calendrier, export ICS, inscription puis annulation de liste d’attente, réception WebSocket, déconnexion. La réservation réelle de bout en bout reste bloquée par l’absence de FleetEligibility M4. L’activation TOTP initiale, une recette sur téléphone physique et l’import ICS dans une application externe restent à vérifier.

Flutter a désinstallé puis réinstallé l’application de l’émulateur après une erreur INSTALL_FAILED_INSUFFICIENT_STORAGE. Les données locales de cette installation ont pu être effacées.
