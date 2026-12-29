import 'dart:async';

import '../../features/administration/data/datasources/administration_remote_data_sources.dart';
import '../../features/administration/data/datasources/native_document_files.dart';
import '../../features/administration/data/repositories/administration_repositories_impl.dart';
import '../../features/auth/data/datasources/api_transport.dart' as m1;
import '../../features/auth/data/datasources/auth_remote_data_source.dart';
import '../../features/auth/data/datasources/authorized_transport.dart';
import '../../features/auth/data/datasources/session_store.dart';
import '../../features/auth/data/repositories/auth_repository_impl.dart';
import '../../features/auth/domain/entities/failure.dart';
import '../../features/auth/domain/entities/session.dart';
import '../../features/auth/domain/entities/user_role.dart';
import '../../features/auth/domain/usecases/auth_usecases.dart';
import '../../features/packages/data/datasources/package_remote_data_source.dart';
import '../../features/packages/data/repositories/package_repository_impl.dart';
import '../errors/api_failure.dart';
import 'm1_dependencies.dart';
import 'session_bridge.dart';

/// Relie l'authentification de M1 au socle commun : `sessionChanges` alimente [SessionBridge],
/// et les écrans de M1 reçoivent leurs dépôts.
class M1Wiring {
  M1Wiring({required m1.ApiTransport http, required SessionStore store, required this.bridge}) {
    authorized = AuthorizedTransport(
      inner: http,
      store: store,
      refresh: (token) => _remote.refresh(token),
      onSessionChanged: (session) => _repository.notifySessionChanged(session),
    );
    _remote = AuthRemoteDataSource(public: http, authorized: authorized);
    _repository = AuthRepositoryImpl(remote: _remote, store: store);
    _changes = _repository.sessionChanges.listen(_apply);
  }

  final SessionBridge bridge;
  late final AuthorizedTransport authorized;
  late final AuthRemoteDataSource _remote;
  late final AuthRepositoryImpl _repository;
  late final StreamSubscription<Session?> _changes;
  AuthUser? _user;

  late final AuthUseCases auth = AuthUseCases(_repository);
  late final Logout logout = Logout(_repository);

  /// Session conservée sur l'appareil : à appeler avant d'afficher l'application.
  Future<void> restore() async => _apply(await RestoreSession(_repository)());

  void _apply(Session? session) {
    if (session == null) {
      _user = null;
      if (bridge.session != null) bridge.disconnect();
      return;
    }
    final user = session.user, known = _user;
    // Simple renouvellement du jeton : reconnecter fermerait l'écran en cours.
    if (known != null && known.id == user.id && known.role == user.role) return;
    _user = user;
    bridge.connect(memberSession(user), () => _headers(user.id));
  }

  Future<Map<String, String>> _headers(String userId) async {
    final Session? session;
    try {
      session = await authorized.currentValidSession();
    } on DomainFailure catch (e) {
      // Les écrans de M2 n'attendent que des ApiFailure.
      throw ApiFailure(e.isNetwork ? 0 : e.statusCode ?? 500, e.isNetwork ? 'NETWORK_UNAVAILABLE' : e.code);
    }
    if (session == null || session.user.id != userId) {
      throw const ApiFailure(401, 'AUTHENTICATION_REQUIRED');
    }
    return {'Authorization': 'Bearer ${session.accessToken}'};
  }

  /// Dépendances des écrans de M1 pour l'utilisateur connecté.
  M1Dependencies compose() {
    final user = _user!;
    return M1Dependencies(
      role: user.role,
      userId: user.id,
      displayName: '${user.firstName} ${user.lastName}',
      packages: PackageRepositoryImpl(PackageRemoteDataSource(authorized)),
      accounts: AccountAdminRepositoryImpl(AccountAdminRemoteDataSource(authorized)),
      dossiers: DossierRepositoryImpl(DossierRemoteDataSource(authorized)),
      audit: AuditRepositoryImpl(AuditRemoteDataSource(authorized)),
      picker: NativeDocumentPicker(),
      files: NativeDocumentFiles(),
    );
  }

  Future<void> dispose() => _changes.cancel();
}

/// Conversion écrite par M2 dans `integration/m2-final`, reprise à l'identique.
///
/// Droits affichés par les écrans de M2 : la matrice de `StudentAccessAdapter` côté serveur, qui
/// reste seul juge.
MemberSession memberSession(AuthUser user) {
  final staff = user.role.isBackOffice;
  final student = user.role == UserRole.student, instructor = user.role == UserRole.instructor;
  return MemberSession(
    actorId: user.id,
    displayName: '${user.firstName} ${user.lastName}',
    studentId: student ? user.id : null,
    instructorId: instructor ? user.id : null,
    permissions: {
      'VIEW_TYPES',
      'VIEW_LESSON',
      'VIEW_CALENDAR',
      if (staff || student) ...{'REQUEST_LESSON', 'CONFIRM_LESSON', 'CANCEL_LESSON', 'RESCHEDULE_LESSON'},
      if (staff || instructor) ...{'RUN_LESSON', 'DECLARE_ABSENCE', 'MANAGE_AVAILABILITY', 'REQUEST_LEAVE'},
      if (staff) ...{
        'MANAGE_TYPES',
        'SCHEDULE_LESSON',
        'ARBITRATE',
        'OVERRIDE_BALANCE',
        'APPROVE_LEAVE',
        'VIEW_GLOBAL_CALENDAR',
      },
    },
  );
}
