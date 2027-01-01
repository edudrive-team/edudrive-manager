import 'package:material_ui/material_ui.dart';

import '../../features/administration/domain/repositories/administration_repositories.dart';
import '../../features/administration/domain/repositories/document_files.dart';
import '../../features/administration/domain/usecases/administration_usecases.dart';
import '../../features/auth/domain/entities/admin_permission.dart';
import '../../features/auth/domain/entities/user_role.dart';
import '../../features/auth/domain/repositories/auth_repository.dart';
import '../../features/auth/domain/repositories/google_identity.dart';
import '../../features/auth/domain/usecases/auth_usecases.dart';
import '../../features/auth/presentation/state/biometric_controller.dart';
import '../../features/auth/presentation/widgets/biometric_widgets.dart';
import '../../features/packages/domain/repositories/package_repository.dart';
import '../../features/packages/domain/usecases/package_usecases.dart';

/// Dépendances des écrans de M1 (forfaits et administration), sur le modèle de [M2Dependencies].
///
/// Le rôle et ses droits viennent de la session ouverte par M1 (`AuthUser`) ; ils décident des
/// écrans et des actions affichés. Le serveur reste l'arbitre : un écran masqué n'est pas une sécurité.
/// Les écrans n'appellent que les cas d'usage du domaine, jamais les dépôts directement.
class M1Dependencies {
  M1Dependencies({
    required this.role,
    Set<AdminPermission>? permissions,
    required this.userId,
    required this.displayName,
    required AuthRepository auth,
    required this.biometrics,
    required PackageRepository packages,
    required AccountAdminRepository accounts,
    required DossierRepository dossiers,
    required AuditRepository audit,
    required SettingsRepository settings,
    required PrivacyRepository privacy,
    required this.picker,
    required this.files,
    GoogleIdentity google = const NoGoogleIdentity(),
  })  : permissions = permissions ?? AdminPermission.defaultsOf(role),
        myProfile = GetMyProfile(auth),
        updateMyProfile = UpdateMyProfile(auth, google),
        changePassword = ChangePassword(auth),
        verifyMyContact = VerifyMyContact(auth),
        offeredCategories = GetOfferedCategories(auth),
        profilePhoto = ManageProfilePhoto(dossiers),
        myPackage = GetMyPackage(packages),
        myLedger = GetMyLedger(packages),
        offers = GetOffers(packages),
        saveOffer = SaveOffer(packages),
        packagesOverview = GetPackagesOverview(packages),
        studentPackages = GetStudentPackages(packages),
        assignPackage = AssignPackage(packages),
        adjustPackage = AdjustPackageMinutes(packages),
        extendPackage = ExtendPackage(packages),
        searchStudents = SearchStudents(accounts),
        getStudent = GetStudent(accounts),
        updateStudent = UpdateStudent(accounts),
        registerStudent = RegisterStudentAtDesk(accounts),
        searchStaff = SearchStaff(accounts),
        manageStaff = ManageStaff(accounts),
        accountContacts = ManageAccountContacts(accounts),
        manageSettings = ManageSettings(settings),
        manageRoles = ManageRoles(settings),
        erasureRequests = DecideErasureRequests(privacy),
        reviewDossier = ReviewStudentDossier(dossiers),
        auditLog = BrowseAuditLog(audit);

  final UserRole role;

  /// Droits d'administration du rôle : écrans et boutons affichés.
  final Set<AdminPermission> permissions;

  bool can(AdminPermission permission) => permissions.contains(permission);

  final String userId;
  final String displayName;

  /// Accès à l'appareil pour les pièces (photo au guichet, ouverture d'un fichier téléchargé).
  final DocumentPicker picker;
  final DocumentFiles files;

  /// Déverrouillage biométrique de cet appareil (option de la page profil).
  final BiometricController biometrics;

  final GetMyProfile myProfile;
  final UpdateMyProfile updateMyProfile;
  final ChangePassword changePassword;
  final VerifyMyContact verifyMyContact;
  final GetOfferedCategories offeredCategories;
  final ManageProfilePhoto profilePhoto;
  final GetMyPackage myPackage;
  final GetMyLedger myLedger;
  final GetOffers offers;
  final SaveOffer saveOffer;
  final GetPackagesOverview packagesOverview;
  final GetStudentPackages studentPackages;
  final AssignPackage assignPackage;
  final AdjustPackageMinutes adjustPackage;
  final ExtendPackage extendPackage;
  final SearchStudents searchStudents;
  final GetStudent getStudent;
  final UpdateStudent updateStudent;
  final RegisterStudentAtDesk registerStudent;
  final SearchStaff searchStaff;
  final ManageStaff manageStaff;
  final ManageAccountContacts accountContacts;
  final ManageSettings manageSettings;
  final ManageRoles manageRoles;
  final DecideErasureRequests erasureRequests;
  final ReviewStudentDossier reviewDossier;
  final BrowseAuditLog auditLog;
}

class M1Scope extends InheritedWidget {
  /// [child] est l'application connectée ; la proposition du déverrouillage biométrique s'affiche
  /// dessous après une première connexion.
  M1Scope({super.key, required this.dependencies, required Widget child})
      : super(child: BiometricOffer(controller: dependencies.biometrics, child: child));
  final M1Dependencies dependencies;

  static M1Dependencies of(BuildContext context) =>
      context.dependOnInheritedWidgetOfExactType<M1Scope>()!.dependencies;

  static M1Dependencies? maybeOf(BuildContext context) =>
      context.dependOnInheritedWidgetOfExactType<M1Scope>()?.dependencies;

  @override
  bool updateShouldNotify(M1Scope old) => dependencies != old.dependencies;
}
