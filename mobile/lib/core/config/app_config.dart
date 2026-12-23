import 'package:flutter/foundation.dart';

class AppConfig {
  AppConfig({required this.apiUrl, this.schoolZone = 'Africa/Casablanca'}) {
    final uri = Uri.parse(apiUrl);
    if (!uri.hasAuthority || !['http', 'https'].contains(uri.scheme)) {
      throw ArgumentError('Adresse du serveur invalide.');
    }
    // Le HTTP de développement ne doit jamais être activé par un build de production.
    if (kReleaseMode && uri.scheme != 'https') {
      throw ArgumentError('HTTPS obligatoire en production.');
    }
  }
  final String apiUrl;
  final String schoolZone;
  factory AppConfig.environment() => AppConfig(
    apiUrl: const String.fromEnvironment(
      'EDUDRIVE_API_URL',
      defaultValue: kReleaseMode
          ? 'https://api.invalid'
          : 'http://10.0.2.2:8080',
    ),
    schoolZone: const String.fromEnvironment(
      'EDUDRIVE_SCHOOL_ZONE',
      defaultValue: 'Africa/Casablanca',
    ),
  );
}
