import '../../../auth/data/models/json_read.dart';
import '../../domain/entities/package_entities.dart';

class PackageModels {
  PackageModels._();

  static PackageOffer offer(Map<String, dynamic> j) => PackageOffer(
        id: str(j, 'id'),
        name: str(j, 'name'),
        licenseCategory: str(j, 'licenseCategory'),
        drivingMinutes: integer(j, 'drivingMinutes'),
        mockExams: integer(j, 'mockExams'),
        validityDays: integer(j, 'validityDays'),
        active: boolean(j, 'active'),
      );

  static Map<String, dynamic> offerDraft(OfferDraft d) => {
        'name': d.name.trim(),
        'licenseCategory': d.licenseCategory,
        'drivingMinutes': d.drivingMinutes,
        'mockExams': d.mockExams,
        'validityDays': d.validityDays,
        'active': d.active,
      };

  static StudentPackage package(Map<String, dynamic> j) => StudentPackage(
        id: str(j, 'id'),
        studentId: str(j, 'studentId'),
        offerId: str(j, 'offerId'),
        offerName: str(j, 'offerName'),
        licenseCategory: str(j, 'licenseCategory'),
        status: PackageStatus.fromApi(str(j, 'status')),
        startsOn: date(j, 'startsOn'),
        expiresOn: date(j, 'expiresOn'),
        totalMinutes: integer(j, 'totalMinutes'),
        heldMinutes: integer(j, 'heldMinutes'),
        consumedMinutes: integer(j, 'consumedMinutes'),
        availableMinutes: integer(j, 'availableMinutes'),
        totalMockExams: integer(j, 'totalMockExams'),
        usedMockExams: integer(j, 'usedMockExams'),
        alerts: strings(j, 'alerts').map(PackageAlert.fromApi).toSet(),
        version: integer(j, 'version'),
      );

  static LedgerEntry ledger(Map<String, dynamic> j) => LedgerEntry(
        id: str(j, 'id'),
        type: LedgerEntryType.fromApi(str(j, 'type')),
        minutesDelta: integer(j, 'minutesDelta'),
        lessonId: optStr(j, 'lessonId'),
        reason: optStr(j, 'reason'),
        authorId: optStr(j, 'authorId'),
        createdAt: instant(j, 'createdAt'),
      );

  static PackageOverviewItem overviewItem(Map<String, dynamic> j) => PackageOverviewItem(
        studentId: str(j, 'studentId'),
        firstName: str(j, 'firstName'),
        lastName: str(j, 'lastName'),
        package: package(j['pkg'] as Map<String, dynamic>),
      );
}
