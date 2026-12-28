import '../../features/administration/data/datasources/administration_remote_data_sources.dart';
import '../../features/administration/domain/entities/accounts.dart';
import '../../features/auth/domain/entities/user_role.dart';
import '../../features/packages/data/datasources/package_remote_data_source.dart';
import '../../features/packages/domain/entities/package_entities.dart';
import '../network/api_transport.dart';
import 'resource_directory.dart';
import 'session_bridge.dart';

/// Annuaire M2 à instancier avec les clients authentifiés de la session M1.
class ConnectedDirectory implements ResourceDirectory {
  ConnectedDirectory({
    required this.session,
    required this.accounts,
    required this.packages,
    required this.api,
  });

  final MemberSession session;
  final AccountAdminRemoteDataSource accounts;
  final PackageRemoteDataSource packages;
  final ApiTransport api;

  // Cette permission M2 est réservée au secrétaire et à l'administrateur.
  bool get _backOffice => session.can('MANAGE_TYPES');

  @override
  Future<List<ResourceOption>> students() async {
    final ownId = session.studentId;
    if (ownId != null) return [ResourceOption(ownId, session.displayName)];
    if (!_backOffice) throw const DirectoryUnavailable();

    final options = <ResourceOption>[];
    for (var page = 0; ; page++) {
      final result = await accounts.searchStudents(
        StudentSearch(page: page, status: StudentStatus.active),
      );
      options.addAll([
        for (final row in result.items)
          if (row.accountStatus == AccountStatus.active)
            ResourceOption(row.id, '${row.firstName} ${row.lastName}'),
      ]);
      if (!result.hasNext) return options;
    }
  }

  @override
  Future<List<ResourceOption>> instructors() async {
    final rows = await api.request('GET', '/api/v1/instructors') as List;
    return [
      for (final row in rows)
        ResourceOption(
          row['id'] as String,
          '${row['firstName']} ${row['lastName']}',
          subtitle: (row['categories'] as List).join(', '),
        ),
    ];
  }

  @override
  Future<List<ResourceOption>> vehicles() async {
    // M4 expose une fiche de gestion complète. Le catalogue élève est à valider séparément.
    if (!_backOffice) throw const DirectoryUnavailable();
    final rows = await api.request('GET', '/api/fleet/vehicles') as List;
    return [
      for (final row in rows)
        ResourceOption(
          row['id'] as String,
          row['registration'] as String,
          subtitle: '${row['make']} ${row['model']}',
        ),
    ];
  }

  @override
  Future<PackageSummary?> packageFor(String studentId) async {
    final StudentPackage? pack;
    if (session.studentId == studentId) {
      pack = await packages.myPackage();
    } else if (_backOffice) {
      pack = (await packages.studentPackages(studentId))
          .where((candidate) => candidate.status == PackageStatus.active)
          .firstOrNull;
    } else {
      return null;
    }
    if (pack == null) return null;
    return PackageSummary(
      availableMinutes: pack.availableMinutes,
      validUntil: pack.expiresOn,
    );
  }
}
