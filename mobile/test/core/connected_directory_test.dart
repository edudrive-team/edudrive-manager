import 'dart:typed_data';

import 'package:edudrive_mobile/core/config/connected_directory.dart';
import 'package:edudrive_mobile/core/config/resource_directory.dart';
import 'package:edudrive_mobile/core/config/session_bridge.dart';
import 'package:edudrive_mobile/core/network/api_transport.dart';
import 'package:edudrive_mobile/features/administration/data/datasources/administration_remote_data_sources.dart';
import 'package:edudrive_mobile/features/packages/data/datasources/package_remote_data_source.dart';
import 'package:flutter_test/flutter_test.dart';

import '../support/fake_transport.dart';

class CatalogApi implements ApiTransport {
  final paths = <String>[];

  @override
  Future<dynamic> request(
    String method,
    String path, {
    Map<String, String>? query,
    Map<String, String>? headers,
    Map<String, dynamic>? body,
    String? encodedBody,
  }) async {
    paths.add(path);
    return switch (path) {
      '/api/v1/instructors' => [
        {
          'id': 'moniteur',
          'firstName': 'Lina',
          'lastName': 'Amrani',
          'categories': ['B'],
        },
      ],
      '/api/fleet/vehicles' => [
        {
          'id': 'vehicule',
          'registration': '123-B',
          'make': 'Marque',
          'model': 'Modèle',
        },
      ],
      _ => throw StateError('Route inattendue : $path'),
    };
  }

  @override
  DateTime get serverNow => DateTime.now().toUtc();

  @override
  Future<Uint8List> download(String path, {Map<String, String>? query}) =>
      throw UnsupportedError(path);
}

void main() {
  test('L’élève utilise ses propres données et l’annuaire public aux comptes autorisés', () async {
    final api = CatalogApi();
    final m1 = FakeTransport((request) async {
      expect(request.path, '/api/v1/me/package');
      return apiError(404, 'NO_PACKAGE');
    });
    final directory = ConnectedDirectory(
      session: MemberSession(
        actorId: 'eleve',
        studentId: 'eleve',
        displayName: 'Élève',
        permissions: {},
      ),
      accounts: AccountAdminRemoteDataSource(m1),
      packages: PackageRemoteDataSource(m1),
      api: api,
    );
    expect((await directory.students()).single.id, 'eleve');
    expect((await directory.instructors()).single.label, 'Lina Amrani');
    expect(await directory.packageFor('eleve'), isNull);
    expect(await directory.packageFor('autre'), isNull);
    await expectLater(
      directory.vehicles(),
      throwsA(isA<DirectoryUnavailable>()),
    );
    expect(m1.requests.map((r) => r.path), ['/api/v1/me/package']);
    expect(api.paths, ['/api/v1/instructors']);
  });

  test(
    'Le secrétariat utilise les routes de gestion avec la permission M2',
    () async {
      final api = CatalogApi();
      final m1 = FakeTransport((request) async {
        return switch (request.path) {
          '/api/v1/admin/students' => jsonResponse(200, {
            'items': [],
            'total': 0,
            'page': 0,
            'size': 20,
          }),
          '/api/v1/admin/students/eleve/packages' => jsonResponse(200, []),
          _ => throw StateError('Route inattendue : ${request.path}'),
        };
      });
      final directory = ConnectedDirectory(
        session: MemberSession(
          actorId: 'secretaire',
          displayName: 'Secrétariat',
          permissions: {'MANAGE_TYPES'},
        ),
        accounts: AccountAdminRemoteDataSource(m1),
        packages: PackageRemoteDataSource(m1),
        api: api,
      );
      expect(await directory.students(), isEmpty);
      expect((await directory.vehicles()).single.id, 'vehicule');
      expect(await directory.packageFor('eleve'), isNull);
      expect(m1.requests.map((r) => r.path), [
        '/api/v1/admin/students',
        '/api/v1/admin/students/eleve/packages',
      ]);
    },
  );
}
