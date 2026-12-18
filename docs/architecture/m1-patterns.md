# Design patterns du module M1 (comptes, sécurité, forfaits, administration)

Cahier des charges §5.3 et livrable 4 : chaque pattern retenu est documenté par un diagramme de
classes et une justification. Ce document ne liste que des patterns **réellement présents dans le
code**, avec les fichiers qui le prouvent. Les diagrammes PlantUML sont dans
[`docs/uml/m1/`](../uml/m1/).

> Le §5.3 annonce « les cas d'usage suivants », mais aucune liste ne suit dans le PDF fourni : les
> patterns ci-dessous partent donc des besoins réels de M1.

Chemins abrégés : `…/` = `backend/src/main/java/com/edudrive/`.

| # | Pattern | Où dans M1 | Problème résolu | Diagramme |
|---|---------|-----------|-----------------|-----------|
| 1 | Adapter (ports et adaptateurs) | `StudentAccessAdapter`, `PackageLedgerAdapter`, `ZxingQrCodeRenderer` | Fournir à M2 les contrats qu'il a définis, sans qu'il dépende de M1 | [01](../uml/m1/01-adapter-ports.puml) |
| 2 | Repository | `UserAccounts` → `JpaUserAccountsAdapter`, etc. | Un domaine qui ne connaît ni SQL ni JPA | [02](../uml/m1/02-repository.puml) |
| 3 | Strategy | `CodeSender`, `FileStorage` | Changer d'envoi des codes ou de stockage sans toucher aux services | [03](../uml/m1/03-strategy.puml) |
| 4 | Observer | `OneTimeCodeService` → `CodeDelivery`, `AccountStatusService` → `SessionTermination` | Réagir à un fait sans coupler les modules ; agir après le commit | [04](../uml/m1/04-observer.puml) |
| 5 | Point d'extension (plugin) | `PersonalDataContributor` | Export et effacement RGPD multi-domaines sans lire les tables des autres | [05](../uml/m1/05-plugin-personal-data.puml) |
| 6 | Chain of Responsibility | `JwtAuthenticationFilter` dans `SecurityFilterChain` | Authentifier chaque requête, séparé des règles d'accès | [06](../uml/m1/06-chain-of-responsibility.puml) |
| 7 | Decorator | `JwtAuthenticationFilter.AuthenticatedRequest` | Exposer l'utilisateur comme `Principal` sans modifier la requête | [07](../uml/m1/07-decorator.puml) |
| 8 | DTO et fabrique statique | `PackageView.of(…)`, `*Input` | Contrat d'API stable, indépendant des entités | [08](../uml/m1/08-dto-factory.puml) |

---

## 1. Adapter : ports et adaptateurs

**Problème.** M2 (réservations) doit vérifier les droits d'un élève et retenir des minutes sur son
forfait. Si M2 appelait directement les services de M1, les deux modules seraient couplés, et M2 ne
pourrait pas être testé seul.

**Solution.** M2 définit les interfaces dont il a besoin (`StudentAccess`, `PackageLedger`). M1 les
implémente par des adaptateurs qui traduisent vers ses propres ports. Même principe en interne :
la bibliothèque ZXing est cachée derrière le port `QrCodeRenderer`.

**Preuves.**
- `…/booking/domain/port/StudentAccess.java` et `…/booking/domain/port/PackageLedger.java` : ports définis par M2.
- `…/users/infrastructure/integration/StudentAccessAdapter.java` : `implements StudentAccess`.
- `…/packages/infrastructure/integration/PackageLedgerAdapter.java` : `implements PackageLedger`, `@Transactional(propagation = MANDATORY)`.
- `…/auth/domain/port/QrCodeRenderer.java` et `…/auth/infrastructure/qr/ZxingQrCodeRenderer.java`.

**Bénéfice.** La dépendance va de l'infrastructure de M1 vers le domaine de M2, jamais l'inverse
(inversion des dépendances, SOLID « D »). `MANDATORY` garantit que la retenue de minutes se fait
dans la transaction de la réservation : tout est validé ou tout est annulé. Changer de bibliothèque
QR ne touche qu'une classe.

## 2. Repository

**Problème.** Les services métier (connexion, forfaits, audit) ne doivent dépendre ni de JPA ni du
SQL, sinon ils deviennent difficiles à tester et à faire évoluer.

**Solution.** Chaque agrégat a un port dans `domain/port` qui parle en objets métier
(`Optional<UserAccount> findById(UUID)`). L'implémentation dans `infrastructure/persistence`
utilise Spring Data JPA ou JDBC, et convertit les entités avec un mapper.

**Preuves.**
- `…/users/domain/port/UserAccounts.java` → `…/users/infrastructure/persistence/repository/JpaUserAccountsAdapter.java`, qui utilise `SpringDataUserRepository` et `UserMapper.toDomain`.
- Le même schéma partout : `RefreshTokenRepository` → `JpaRefreshTokenAdapter`, `TotpStore` → `JdbcTotpStore`, `StudentPackages` → `JpaStudentPackageAdapter`, `ErasureRequests` → `JdbcErasureRequests`, `AuditLog` → `JdbcAuditLog`.

**Bénéfice.** C'est la couche « Repository » demandée par le cahier (Controller → Service →
Repository → Entité). Les entités JPA ne sortent jamais de l'infrastructure. Une requête lourde peut
passer en JDBC (`JdbcAccountDirectory`) sans changer les services.

## 3. Strategy

**Problème.** L'envoi des codes (e-mail ou SMS, fourni par M4) et le stockage des fichiers (disque
local aujourd'hui, objet distant demain) varient selon l'environnement. Ces choix ne doivent pas se
coder en dur dans les services.

**Solution.** Une interface par famille d'algorithmes. Les implémentations sont choisies par
configuration (`@ConditionalOnProperty`) et injectées par Spring.

**Preuves.**
- `…/auth/domain/port/CodeSender.java` et `…/auth/infrastructure/delivery/LogCodeSender.java` : actif seulement si `edudrive.security.code.log-delivery=true`, pour la démo.
- `…/auth/application/service/CodeDelivery.java` : contexte qui lit la stratégie via `ObjectProvider<CodeSender>`. Sans stratégie, il renvoie `503 CODE_DELIVERY_UNAVAILABLE`, jamais un faux succès.
- `…/administration/domain/port/FileStorage.java` et `…/administration/infrastructure/storage/LocalFileStorage.java` : `edudrive.storage.provider=local` par défaut. Utilisé par `FileIntake`, `DossierService` et `ProfilePhotoService`.

**Bénéfice.** Ouvert/fermé (SOLID « O ») : M4 ajoute un `CodeSender` e-mail ou SMS sans modifier
une ligne de M1. Par sécurité, l'envoi dans les logs est désactivé par défaut dans le dépôt.

## 4. Observer : événements de domaine

**Problème.**
1. Un code ne doit être envoyé que si la transaction qui l'enregistre est validée. Sinon,
   l'utilisateur reçoit un code qui n'existe pas en base.
2. Désactiver un compte (module `users`) doit fermer ses sessions (module `auth`), sans que `users`
   dépende de `auth`.

**Solution.** L'émetteur publie un événement via `ApplicationEventPublisher`. Les observateurs
s'abonnent avec `@EventListener`, ou avec `@TransactionalEventListener(AFTER_COMMIT)` pour agir
seulement après le commit.

**Preuves.**
- `…/auth/application/service/OneTimeCodeService.java` (`events.publishEvent(new CodeMessage(…))`) → `…/auth/application/service/CodeDelivery.java` (`@TransactionalEventListener(phase = AFTER_COMMIT)`).
- `…/users/application/service/AccountStatusService.java` (`publishEvent(new AccountDeactivated(id))`) → `…/auth/application/service/SessionTermination.java` (`@EventListener`, `refreshTokens.revokeAll`).
- Événement : `…/users/domain/model/AccountDeactivated.java`.

**Bénéfice.** Couplage faible, et aucune dépendance circulaire entre `users` et `auth`. Un nouvel
abonné (par exemple une notification de M4) s'ajoute sans modifier l'émetteur. Une erreur d'envoi
est journalisée sans le code, et sans annuler l'opération déjà validée.

## 5. Point d'extension (plugin) : `PersonalDataContributor`

**Problème.** Le RGPD (§3.5.9) impose d'exporter et d'effacer toutes les données d'un élève. Ces
données sont réparties dans les modules des quatre membres, et `REPARTITION.md` §5 interdit de lire
les tables d'un autre domaine.

**Solution.** M1 publie un port public. Chaque domaine l'implémente pour sa part : `export`,
`files`, `erasureBlockers` et `erase`. Spring injecte **toutes** les implémentations dans une
`List<PersonalDataContributor>`. C'est une variante de Strategy où l'on applique toutes les
stratégies, pas une seule.

**Preuves.**
- `…/administration/domain/port/PersonalDataContributor.java`.
- Implémentations M1 : `…/users/infrastructure/privacy/AccountDataContributor.java`, `…/administration/infrastructure/privacy/DossierDataContributor.java`, `…/administration/infrastructure/privacy/ActivityDataContributor.java`, `…/packages/infrastructure/privacy/PackageDataContributor.java`.
- Utilisateurs : `…/administration/application/service/PersonalDataExportService.java` et `…/administration/application/service/ErasureService.java` (boucle `for (var c : contributors)`).

**Bénéfice.** Ajouter le domaine de M2, M3 ou M4, c'est ajouter une classe : aucun service n'est
modifié. L'export fonctionne déjà avec la seule partie M1. Les méthodes `default` (`files`,
`erasureBlockers`) évitent d'imposer du code inutile (SOLID « I »). Si un contributeur échoue,
l'effacement entier est annulé : on n'obtient jamais un élève à moitié anonymisé.

## 6. Chain of Responsibility : filtre JWT

**Problème.** Chaque requête doit être authentifiée par jeton. Les règles d'accès par rôle et la
gestion des erreurs 401/403 sont des responsabilités distinctes.

**Solution.** Spring Security organise des filtres en chaîne. M1 y insère son maillon
`JwtAuthenticationFilter` avant `UsernamePasswordAuthenticationFilter`. Il place l'utilisateur
dans le `SecurityContext` si le jeton est valide et le compte actif, puis passe la main
(`chain.doFilter`). Les maillons suivants appliquent les règles d'accès.

**Preuves.**
- `…/security/JwtAuthenticationFilter.java` : `extends OncePerRequestFilter`, `chain.doFilter(…)`.
- `…/security/SecurityConfig.java` : `addFilterBefore(new JwtAuthenticationFilter(jwt, users), UsernamePasswordAuthenticationFilter.class)`.

**Bénéfice.** Responsabilité unique (SOLID « S ») : le filtre authentifie, il n'autorise pas. Un
jeton absent n'est pas une erreur pour lui : les routes publiques (`/auth/**`, `/school`)
fonctionnent sans cas particulier. Un compte désactivé est refusé dès la requête suivante, car le
filtre relit son statut.

## 7. Decorator : `AuthenticatedRequest`

**Problème.** Les contrôleurs de tous les modules lisent `Principal.getName()`, qui doit valoir
l'UUID de l'utilisateur (contrat commun avec M2). L'intégration servlet de Spring Security est
désactivée (`servletApi(disable)`), donc la requête d'origine ne fournit pas ce `Principal`.

**Solution.** `AuthenticatedRequest extends HttpServletRequestWrapper` enveloppe la requête. Elle
redéfinit seulement `getUserPrincipal()`, `getRemoteUser()` et `isUserInRole()`, et délègue tout le
reste (en-têtes, corps…) à la requête d'origine.

**Preuves.**
- `…/security/JwtAuthenticationFilter.java` : classe interne `AuthenticatedRequest` et `chain.doFilter(new AuthenticatedRequest(request, user.get()), response)`.
- `…/security/AuthenticatedUser.java` : `implements Principal`, `getName()` renvoie `id.toString()`.

**Bénéfice.** Le comportement est ajouté sans modifier ni sous-classer la requête du conteneur.
L'identité est garantie de façon uniforme pour M2, M3 et M4.

## 8. DTO et fabrique statique

**Problème.** Exposer directement les entités JPA ou les objets du domaine figerait le schéma de la
base dans l'API. On risquerait aussi de divulguer des champs sensibles (hash du mot de passe,
secret TOTP).

**Solution.** Des records d'entrée validés (`AssignInput`, `LoginInput`…) et des records de sortie
(`PackageView`, `SessionView`…). Chaque vue se construit par une méthode de fabrique statique
`of(…)` qui choisit les champs exposés.

**Preuves.**
- `…/packages/web/dto/PackageDtos.java` : `OfferView.of`, `PackageView.of`, `LedgerView.of`, `OverviewView.of`.
- `…/packages/web/controller/PackageAdminController.java` : `return PackageView.of(packages.assign(…))`.
- Même schéma dans `…/auth/web/dto/AuthDtos.java`, `…/users/web/dto/UserDtos.java`, `…/administration/web/dto/`.

**Bénéfice.** Séparation web / application / domaine, exigée par l'architecture du projet. Le
contrat JSON documenté dans Swagger ne change pas si une table évolue. Aucun secret ne sort par
erreur.

---

## Principes transverses (§5.3 : SOLID, injection de dépendances)

- **Injection par constructeur** partout : aucun `new` de service, aucun champ `@Autowired`, des dépendances `final`. Les tests remplacent un port par un faux, par exemple les contributeurs de `PersonalDataExportServiceTests`.
- **Dépendances vers le domaine** : `web → application → domain ← infrastructure`. Les ports sont dans `domain/port`, les implémentations dans `infrastructure`.
- **Secrets** : TOTP chiffré en AES-GCM (`…/security/SecretCipher.java`), codes et jetons stockés hachés.

## Patterns volontairement non revendiqués

- **Singleton** : les beans Spring sont uniques par conteneur, mais c'est le framework, pas un choix de conception de M1.
- **State** : les statuts (`ErasureRequest`, `PackageStatus`, `UserStatus`) sont des énumérations avec des transitions contrôlées dans les services, pas des classes d'état polymorphes.
- **Builder** : seulement utilisé à travers des bibliothèques (`Jwts.builder()` de JJWT), sans builder écrit par M1.

## Côté mobile

La couche data Flutter de M1 (branche `feature/auth-admin-mobile`, PR à venir) reprend Repository
et Adapter (`AuthRepositoryImpl` sur `AuthRemoteDataSource`). Elle ajoute un Decorator :
`AuthorizedTransport` enveloppe `ApiTransport` pour ajouter le jeton et faire un seul refresh à la
fois. Ces patterns seront ajoutés ici, avec leur diagramme, après la fusion de cette branche.
