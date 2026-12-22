class ResourceOption {
  const ResourceOption(this.id, this.label, {this.subtitle});
  final String id;
  final String label;
  final String? subtitle;
}

class PackageSummary {
  const PackageSummary({required this.availableMinutes, this.validUntil});
  final int availableMinutes;
  final DateTime? validUntil;
}

/// Adaptateurs de lecture fournis par M1/M4 ; aucun catalogue fictif dans l'application.
abstract interface class ResourceDirectory {
  Future<List<ResourceOption>> students();
  Future<List<ResourceOption>> instructors();
  Future<List<ResourceOption>> vehicles();
  Future<PackageSummary?> packageFor(String studentId);
}

class UnconnectedDirectory implements ResourceDirectory {
  const UnconnectedDirectory();
  Future<List<ResourceOption>> _missing() =>
      Future.error(const DirectoryUnavailable());
  @override
  Future<List<ResourceOption>> students() => _missing();
  @override
  Future<List<ResourceOption>> instructors() => _missing();
  @override
  Future<List<ResourceOption>> vehicles() => _missing();
  @override
  Future<PackageSummary?> packageFor(String studentId) async => null;
}

class DirectoryUnavailable implements Exception {
  const DirectoryUnavailable();
}
