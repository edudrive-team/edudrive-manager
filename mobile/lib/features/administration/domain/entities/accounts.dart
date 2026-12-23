import '../../../auth/domain/entities/user_role.dart';

/// Élève vu par le secrétariat (`StudentView`).
class StudentAccount {
  const StudentAccount({
    required this.id,
    required this.firstName,
    required this.lastName,
    required this.email,
    required this.phone,
    required this.accountStatus,
    required this.licenseCategory,
    required this.studentStatus,
    required this.referentInstructorId,
    required this.version,
  });

  final String id;
  final String firstName;
  final String lastName;
  final String? email;
  final String? phone;
  final AccountStatus accountStatus;
  final String licenseCategory;
  final StudentStatus studentStatus;
  final String? referentInstructorId;
  final int version;

  String get fullName => '$firstName $lastName';
}

/// Inscription au guichet : le compte est actif tout de suite (§3.3.1).
class NewStudent {
  const NewStudent({
    this.email,
    this.phone,
    required this.firstName,
    required this.lastName,
    required this.licenseCategory,
    required this.initialPassword,
    this.referentInstructorId,
  });

  final String? email;
  final String? phone;
  final String firstName;
  final String lastName;
  final String licenseCategory;
  final String initialPassword;
  final String? referentInstructorId;
}

class StudentChanges {
  const StudentChanges({
    this.email,
    this.phone,
    required this.firstName,
    required this.lastName,
    required this.licenseCategory,
    required this.studentStatus,
  });

  final String? email;
  final String? phone;
  final String firstName;
  final String lastName;
  final String licenseCategory;
  final StudentStatus studentStatus;
}

class StudentSearch {
  const StudentSearch({this.text, this.status, this.licenseCategory, this.referentInstructorId, this.page = 0, this.size = 20});

  final String? text;
  final StudentStatus? status;
  final String? licenseCategory;
  final String? referentInstructorId;
  final int page;
  final int size;
}

/// Membre du personnel (`StaffView`).
class StaffMember {
  const StaffMember({
    required this.id,
    required this.role,
    required this.firstName,
    required this.lastName,
    required this.email,
    required this.phone,
    required this.accountStatus,
    required this.categories,
    required this.version,
  });

  final String id;
  final UserRole role;
  final String firstName;
  final String lastName;
  final String? email;
  final String? phone;
  final AccountStatus accountStatus;

  /// Catégories de permis enseignées (moniteurs).
  final List<String> categories;
  final int version;

  String get fullName => '$firstName $lastName';
}

class NewStaffMember {
  const NewStaffMember({
    required this.role,
    this.email,
    this.phone,
    required this.firstName,
    required this.lastName,
    required this.initialPassword,
    this.categories = const {},
  });

  final UserRole role;
  final String? email;
  final String? phone;
  final String firstName;
  final String lastName;
  final String initialPassword;
  final Set<String> categories;
}

class StaffChanges {
  const StaffChanges({this.email, this.phone, required this.firstName, required this.lastName});

  final String? email;
  final String? phone;
  final String firstName;
  final String lastName;
}
