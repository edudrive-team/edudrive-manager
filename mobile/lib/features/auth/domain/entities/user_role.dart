/// Rôle d'un compte. Les noms API sont en majuscules (`STUDENT`, `ADMIN`...).
enum UserRole {
  student,
  instructor,
  secretary,
  admin;

  static UserRole fromApi(String value) => UserRole.values.byName(value.toLowerCase());

  String get apiName => name.toUpperCase();

  /// Personnel de l'auto-école (tout sauf élève).
  bool get isStaff => this != UserRole.student;

  /// Accès au back-office (`/api/v1/admin/**`).
  bool get isBackOffice => this == UserRole.admin || this == UserRole.secretary;
}

/// État d'un compte.
enum AccountStatus {
  pending,
  active,
  disabled,
  locked;

  static AccountStatus fromApi(String value) => AccountStatus.values.byName(value.toLowerCase());

  String get apiName => name.toUpperCase();
}

/// État du dossier d'un élève.
enum StudentStatus {
  active,
  suspended,
  completed,
  archived;

  static StudentStatus fromApi(String value) => StudentStatus.values.byName(value.toLowerCase());

  String get apiName => name.toUpperCase();
}
