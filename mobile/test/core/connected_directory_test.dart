import 'package:edudrive_mobile/core/config/connected_directory.dart';
import 'package:edudrive_mobile/core/config/session_bridge.dart';
import 'package:edudrive_mobile/features/administration/data/datasources/administration_remote_data_sources.dart';
import 'package:edudrive_mobile/features/packages/data/datasources/package_remote_data_source.dart';
import 'package:flutter_test/flutter_test.dart';

import '../support/fake_transport.dart';

void main() {
  test(
    'L’élève utilise le catalogue M4 réduit et son forfait personnel',
    () async {
      final transport = FakeTransport((request) async {
        return switch (request.path) {
          '/api/v1/instructors' => jsonResponse(200, [
            {
              'id': 'i',
              'firstName': 'Lina',
              'lastName': 'Amrani',
              'categories': ['B'],
            },
          ]),
          '/api/fleet/catalog' => jsonResponse(200, [
            {
              'id': 'v',
              'make': 'Marque',
              'model': 'Modèle',
              'licenseCategory': 'B',
              'gearbox': 'MANUAL',
            },
          ]),
          '/api/v1/me/package' => apiError(404, 'NO_PACKAGE'),
          _ => throw StateError('Route inattendue : ${request.path}'),
        };
      });
      final directory = ConnectedDirectory(
        session: MemberSession(
          actorId: 'e',
          studentId: 'e',
          displayName: 'Élève',
          permissions: {},
        ),
        accounts: AccountAdminRemoteDataSource(transport),
        packages: PackageRemoteDataSource(transport),
        api: transport,
      );
      expect((await directory.students()).single.id, 'e');
      expect((await directory.instructors()).single.label, 'Lina Amrani');
      expect((await directory.vehicles()).single.label, 'Marque Modèle');
      expect(await directory.packageFor('e'), isNull);
      expect(await directory.packageFor('autre'), isNull);
      expect(transport.requests.map((r) => r.path), [
        '/api/v1/instructors',
        '/api/fleet/catalog',
        '/api/v1/me/package',
      ]);
    },
  );

  test('Le secrétariat utilise les routes M1 de gestion autorisées', () async {
    final transport = FakeTransport((request) async {
      return switch (request.path) {
        '/api/v1/admin/students' => jsonResponse(200, {
          'items': [],
          'total': 0,
          'page': 0,
          'size': 20,
        }),
        '/api/v1/admin/students/e/packages' => jsonResponse(200, []),
        _ => throw StateError('Route inattendue : ${request.path}'),
      };
    });
    final directory = ConnectedDirectory(
      session: MemberSession(
        actorId: 's',
        displayName: 'Secrétariat',
        permissions: {'MANAGE_TYPES'},
      ),
      accounts: AccountAdminRemoteDataSource(transport),
      packages: PackageRemoteDataSource(transport),
      api: transport,
    );
    expect(await directory.students(), isEmpty);
    expect(await directory.packageFor('e'), isNull);
    expect(transport.requests.map((r) => r.path), [
      '/api/v1/admin/students',
      '/api/v1/admin/students/e/packages',
    ]);
  });
}
