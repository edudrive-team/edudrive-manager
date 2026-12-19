import '../../features/administration/data/datasources/administration_remote_data_sources.dart';
import '../../features/administration/domain/entities/accounts.dart';
import '../../features/auth/domain/entities/paged.dart';
import '../../features/auth/domain/entities/user_role.dart';
import '../../features/packages/data/datasources/package_remote_data_source.dart';
import '../../features/packages/domain/entities/package_entities.dart';
import '../api_client.dart';
import 'resource_directory.dart';
import 'session_bridge.dart';

class ConnectedDirectory implements ResourceDirectory {
  ConnectedDirectory(this.session, this.accounts, this.packages, this.api);
  final MemberSession session;
  final AccountAdminRemoteDataSource accounts;
  final PackageRemoteDataSource packages;
  final EduDriveApi api;
  bool get backOffice => session.can('MANAGE_TYPES');
  Future<List<T>> _pages<T>(Future<Paged<T>> Function(int) load) async {
    final rows = <T>[];
    for (var n = 0; ; n++) {
      final page = await load(n);
      rows.addAll(page.items);
      if (!page.hasNext) return rows;
    }
  }

  @override
  Future<List<ResourceOption>> students() async {
    if (session.studentId != null) {
      return [ResourceOption(session.actorId, session.displayName)];
    }
    if (!backOffice) throw const DirectoryUnavailable();
    final rows = await _pages(
      (n) => accounts.searchStudents(
        StudentSearch(page: n, status: StudentStatus.active),
      ),
    );
    return [
      for (final row in rows)
        if (row.accountStatus == AccountStatus.active)
          ResourceOption(row.id, '${row.firstName} ${row.lastName}'),
    ];
  }

  @override
  Future<List<ResourceOption>> instructors() async {
    if (session.instructorId != null) {
      return [ResourceOption(session.actorId, session.displayName)];
    }
    if (!backOffice) throw const DirectoryUnavailable();
    final rows = await _pages(
      (n) => accounts.searchStaff(UserRole.instructor, null, n, 50),
    );
    return [
      for (final row in rows)
        if (row.accountStatus == AccountStatus.active)
          ResourceOption(row.id, '${row.firstName} ${row.lastName}'),
    ];
  }

  @override
  Future<List<ResourceOption>> vehicles() async {
    if (!backOffice) throw const DirectoryUnavailable();
    final rows = await api.get('/api/fleet/vehicles') as List;
    return [
      for (final row in rows)
        ResourceOption(row['id'] as String, row['registration'] as String),
    ];
  }

  @override
  Future<PackageSummary?> packageFor(String studentId) async {
    StudentPackage? pack;
    if (session.studentId == studentId) {
      pack = await packages.myPackage();
    } else if (backOffice) {
      pack = (await packages.studentPackages(studentId))
          .where((p) => p.status == PackageStatus.active)
          .firstOrNull;
    }
    if (pack == null) return null;
    return PackageSummary(
      availableMinutes: pack.availableMinutes,
      validUntil: pack.expiresOn,
    );
  }
}
