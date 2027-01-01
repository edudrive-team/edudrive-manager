/// Catégorie de permis proposée par l'école (`GET /api/v1/school/license-categories`).
class LicenseCategory {
  const LicenseCategory({required this.code, required this.label});

  final String code;

  /// Libellé du serveur, en français.
  final String label;
}

/// Catégorie vue par l'administrateur ; [active] : proposée aux nouvelles inscriptions.
class ManagedCategory extends LicenseCategory {
  const ManagedCategory({required super.code, required super.label, required this.active});

  final bool active;
}
