import '../../features/administration/data/datasources/administration_remote_data_sources.dart';
import '../../features/administration/domain/entities/accounts.dart';
import '../../features/auth/domain/entities/user_role.dart';
import '../../features/packages/data/datasources/package_remote_data_source.dart';
import '../../features/packages/domain/entities/package_entities.dart';
import '../../features/auth/data/datasources/api_transport.dart';
import '../../features/auth/domain/entities/failure.dart';
import '../errors/api_failure.dart';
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
      final result = await _fromM1(
        () => accounts.searchStudents(
          StudentSearch(page: page, status: StudentStatus.active),
        ),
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
    final rows = await _fromM1(
      () => api.callList(const ApiRequest.get('/api/v1/instructors')),
    );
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
    final rows = await _fromM1(
      () => api.callList(const ApiRequest.get('/api/fleet/catalog')),
    );
    return [
      for (final row in rows)
        ResourceOption(
          row['id'] as String,
          '${row['make']} ${row['model']}',
          subtitle: '${row['licenseCategory']} · ${row['gearbox']}',
        ),
    ];
  }

  @override
  Future<PackageSummary?> packageFor(String studentId) async {
    final StudentPackage? pack;
    if (session.studentId == studentId) {
      pack = await _fromM1(packages.myPackage);
    } else if (_backOffice) {
      pack = (await _fromM1(() => packages.studentPackages(studentId)))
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

Future<T> _fromM1<T>(Future<T> Function() load) async {
  try {
    return await load();
  } on DomainFailure catch (error) {
    throw ApiFailure(
      error.isNetwork ? 0 : error.statusCode ?? 500,
      error.code,
      fields: error.fields,
    );
  }
}
