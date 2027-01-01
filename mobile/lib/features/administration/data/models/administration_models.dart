import '../../../auth/domain/entities/license_categories.dart';
import '../../../auth/data/datasources/api_transport.dart';
import '../../../auth/data/models/auth_models.dart';
import '../../../auth/data/models/json_read.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../domain/entities/accounts.dart';
import '../../domain/entities/audit.dart';
import '../../domain/entities/documents.dart';
import '../../domain/entities/privacy.dart';
import '../../domain/entities/school.dart';

/// Conversion JSON ↔ entités de l'administration.
class AdminModels {
  AdminModels._();

  static const _days = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];

  static StudentAccount student(Map<String, dynamic> j) => StudentAccount(
        id: str(j, 'id'),
        firstName: str(j, 'firstName'),
        lastName: str(j, 'lastName'),
        email: optStr(j, 'email'),
        phone: optStr(j, 'phone'),
        accountStatus: AccountStatus.fromApi(str(j, 'accountStatus')),
        licenseCategory: str(j, 'licenseCategory'),
        studentStatus: StudentStatus.fromApi(str(j, 'studentStatus')),
        referentInstructorId: optStr(j, 'referentInstructorId'),
        version: integer(j, 'version'),
        pending: pendingContacts(j),
        invitedAt: _invitedAt(j),
      );

  static StaffMember staff(Map<String, dynamic> j) => StaffMember(
        id: str(j, 'id'),
        role: UserRole.fromApi(str(j, 'role')),
        firstName: str(j, 'firstName'),
        lastName: str(j, 'lastName'),
        email: optStr(j, 'email'),
        phone: optStr(j, 'phone'),
        accountStatus: AccountStatus.fromApi(str(j, 'accountStatus')),
        categories: strings(j, 'categories'),
        version: integer(j, 'version'),
        pending: pendingContacts(j),
        invitedAt: _invitedAt(j),
      );

  static DateTime? _invitedAt(Map<String, dynamic> j) => j['invitedAt'] == null ? null : instant(j, 'invitedAt');

  static AuditRecord audit(Map<String, dynamic> j) {
    final actor = j['actor'] as Map<String, dynamic>?;
    return AuditRecord(
      id: str(j, 'id'),
      occurredAt: instant(j, 'occurredAt'),
      actor: actor == null
          ? null
          : AuditActor(
              id: str(actor, 'id'),
              name: optStr(actor, 'name'),
              email: optStr(actor, 'email'),
              role: optStr(actor, 'role')),
      actorIp: optStr(j, 'actorIp'),
      module: str(j, 'module'),
      action: str(j, 'action'),
      entityType: optStr(j, 'entityType'),
      entityId: optStr(j, 'entityId'),
      oldValues: j['oldValues'],
      newValues: j['newValues'],
    );
  }

  static WeeklyHours hours(Map<String, dynamic>? json) {
    final out = <int, List<TimeRange>>{};
    (json ?? const {}).forEach((day, ranges) {
      final index = _days.indexOf(day);
      if (index < 0) return;
      out[index + 1] = (ranges as List)
          .cast<Map<String, dynamic>>()
          .map((r) => TimeRange(ClockTime.parse(str(r, 'opens')), ClockTime.parse(str(r, 'closes'))))
          .toList();
    });
    return out;
  }

  static Map<String, dynamic> hoursToJson(WeeklyHours hours) => {
        for (final e in hours.entries)
          _days[e.key - 1]: [
            for (final r in e.value) {'opens': '${r.opens}', 'closes': '${r.closes}'}
          ]
      };

  /// Absents d'un serveur plus ancien.
  static List<MeetingPoint> meetingPoints(Map<String, dynamic> j) => j['meetingPoints'] == null
      ? const []
      : [
          for (final p in objects(j, 'meetingPoints'))
            MeetingPoint(
              id: str(p, 'id'),
              name: str(p, 'name'),
              address: optStr(p, 'address'),
              latitude: (p['latitude'] as num).toDouble(),
              longitude: (p['longitude'] as num).toDouble(),
            ),
        ];

  static ManagedCategory category(Map<String, dynamic> j) =>
      ManagedCategory(code: str(j, 'code'), label: str(j, 'label'), active: boolean(j, 'active'));

  static SchoolInfo schoolInfo(Map<String, dynamic> j) => SchoolInfo(
        name: str(j, 'name'),
        address: optStr(j, 'address'),
        phone: optStr(j, 'phone'),
        email: optStr(j, 'email'),
        openingHours: hours(j['openingHours'] as Map<String, dynamic>?),
        meetingPoints: meetingPoints(j),
      );

  static SchoolSettings settings(Map<String, dynamic> j) => SchoolSettings(
        name: str(j, 'name'),
        address: optStr(j, 'address'),
        phone: optStr(j, 'phone'),
        email: optStr(j, 'email'),
        openingHours: hours(j['openingHours'] as Map<String, dynamic>?),
        meetingPoints: meetingPoints(j),
        documentTypes: objects(j, 'documentTypes')
            .map((d) => DocumentTypeInfo(
                  type: DocumentType.fromApi(str(d, 'code')),
                  label: str(d, 'label'),
                  canExpire: boolean(d, 'canExpire'),
                  required: boolean(d, 'required'),
                ))
            .toList(),
        lowBalanceMinutes: integer(j, 'lowBalanceMinutes'),
        expiringWithinDays: integer(j, 'expiringWithinDays'),
        reminderDays: [...(j['reminderDays'] as List? ?? const []).cast<int>()],
        updatedAt: optInstant(j, 'updatedAt'),
        version: integer(j, 'version'),
      );

  static StudentDocument document(Map<String, dynamic> j) => StudentDocument(
        id: str(j, 'id'),
        type: DocumentType.fromApi(str(j, 'type')),
        typeLabel: str(j, 'typeLabel'),
        status: DocumentStatus.fromApi(str(j, 'status')),
        expiresOn: optDate(j, 'expiresOn'),
        fileName: str(j, 'fileName'),
        contentType: str(j, 'contentType'),
        sizeBytes: integer(j, 'sizeBytes'),
        uploadedAt: instant(j, 'uploadedAt'),
        reviewedAt: optInstant(j, 'reviewedAt'),
        rejectionReason: optStr(j, 'rejectionReason'),
        downloadPath: str(j, 'downloadPath'),
        version: integer(j, 'version'),
      );

  static Dossier dossier(Map<String, dynamic> j) => Dossier(
        studentId: str(j, 'studentId'),
        complete: boolean(j, 'complete'),
        checklist: objects(j, 'checklist')
            .map((i) => ChecklistItem(
                  type: DocumentType.fromApi(str(i, 'type')),
                  label: str(i, 'label'),
                  required: boolean(i, 'required'),
                  status: ChecklistStatus.fromApi(str(i, 'status')),
                  documentId: optStr(i, 'documentId'),
                ))
            .toList(),
        documents: objects(j, 'documents').map(document).toList(),
      );

  static ErasureRequest erasure(Map<String, dynamic> j) => ErasureRequest(
        id: str(j, 'id'),
        userId: str(j, 'userId'),
        status: ErasureStatus.fromApi(str(j, 'status')),
        reason: optStr(j, 'reason'),
        requestedAt: instant(j, 'requestedAt'),
        decidedAt: optInstant(j, 'decidedAt'),
        decisionReason: optStr(j, 'decisionReason'),
        version: integer(j, 'version'),
      );

  static ErasureRequestItem erasureItem(Map<String, dynamic> j) => ErasureRequestItem(
        request: erasure(j['request'] as Map<String, dynamic>),
        firstName: str(j, 'firstName'),
        lastName: str(j, 'lastName'),
        contact: optStr(j, 'contact'),
      );

  static ErasureReview erasureReview(Map<String, dynamic> j) => ErasureReview(
        item: erasureItem(j['item'] as Map<String, dynamic>),
        blockers: ((j['blockers'] as Map<String, dynamic>?) ?? const {})
            .map((domain, reasons) => MapEntry(domain, (reasons as List).cast<String>())),
      );

  /// Nom de fichier de `Content-Disposition` (`filename*=UTF-8''...` prioritaire).
  static DownloadedFile downloaded(ApiResponse response, {required String fallbackName}) {
    final disposition = response.headers['content-disposition'] ?? '';
    final encoded = RegExp(r"filename\*=UTF-8''([^;]+)", caseSensitive: false).firstMatch(disposition);
    final plain = RegExp(r'filename="?([^";]+)"?', caseSensitive: false).firstMatch(disposition);
    final name = encoded != null ? Uri.decodeComponent(encoded.group(1)!) : plain?.group(1) ?? fallbackName;
    return DownloadedFile(
      fileName: name,
      contentType: (response.headers['content-type'] ?? 'application/octet-stream').split(';').first.trim(),
      bytes: response.bodyBytes,
    );
  }
}
