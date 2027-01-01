import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/routing/m1_routes.dart';
import '../../../auth/domain/entities/admin_permission.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/accounts.dart';
import '../../domain/entities/audit.dart';
import '../../domain/entities/documents.dart';
import '../../domain/repositories/document_files.dart';
import '../widgets/account_status_button.dart';
import '../widgets/invitation_status.dart';
import '../widgets/pending_contacts_card.dart';
import '../widgets/referent_dialog.dart';
import '../widgets/student_labels.dart';

typedef StudentFile = ({StudentAccount student, Dossier dossier, Map<String, StaffMember> instructors});

/// Secrétariat et admin : fiche d'un élève, son dossier et ses pièces justificatives.
///
/// L'ouverture du dossier est tracée dans le journal d'audit par le serveur (§4).
class StudentDetailPage extends StatefulWidget {
  const StudentDetailPage({super.key, required this.studentId});
  final String studentId;

  @override
  State<StudentDetailPage> createState() => _StudentDetailPageState();
}

class _StudentDetailPageState extends State<StudentDetailPage> {
  /// Pièce en cours de validation, de refus ou de téléchargement : les boutons sont bloqués.
  /// [_uploading] pendant l'envoi d'une nouvelle pièce.
  String? busyDocument;
  static const _uploading = '__upload__';

  Future<StudentFile> _load(M1Dependencies d) async {
    final instructors = _instructors(d);
    final student = await d.getStudent(widget.studentId);
    final dossier = await d.reviewDossier.open(widget.studentId);
    return (student: student, dossier: dossier, instructors: await instructors);
  }

  /// Le nom du référent est un confort : la fiche s'affiche même sans l'annuaire.
  static Future<Map<String, StaffMember>> _instructors(M1Dependencies d) async {
    try {
      final page = await d.searchStaff(role: UserRole.instructor, size: 100);
      return {for (final m in page.items) m.id: m};
    } catch (_) {
      return const {};
    }
  }

  Future<void> _review(StudentDocument document, Future<void> Function() reload, {required bool accept}) async {
    final d = M1Scope.of(context);
    String? reason;
    if (!accept) {
      reason = await showDialog<String>(context: context, builder: (_) => _RejectDialog(document: document));
      if (reason == null) return;
    }
    setState(() => busyDocument = document.id);
    try {
      if (accept) {
        await d.reviewDossier.validate(widget.studentId, document, expiresOn: document.expiresOn);
      } else {
        await d.reviewDossier.reject(widget.studentId, document, reason: reason!);
      }
      _toast(accept ? 'm1.detail.validatedDone' : 'm1.detail.rejectedDone');
      await reload();
    } catch (e) {
      _toastFailure(e);
    } finally {
      if (mounted) setState(() => busyDocument = null);
    }
  }

  /// Message bref, traduit ; ignoré si la fiche a été quittée entre-temps.
  void _toast(String key) {
    if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(context.t(key))));
  }

  void _toastFailure(Object error) {
    if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(failureMessage(context, error))));
  }

  /// Envoi d'une pièce au nom de l'élève : type, date d'expiration (certificat médical), puis photo.
  Future<void> _upload(Dossier dossier, Future<void> Function() reload, {DocumentType? type}) async {
    final d = M1Scope.of(context);
    final labels = {for (final i in dossier.checklist) i.type: i.label};
    final choice = await showDialog<_UploadChoice>(
      context: context,
      builder: (_) => _UploadDialog(labels: labels, initialType: type),
    );
    if (choice == null || !mounted) return;
    setState(() => busyDocument = _uploading);
    try {
      final file = await d.picker.pick(choice.source);
      if (file == null) return;
      await d.reviewDossier.upload(widget.studentId, choice.type, file, expiresOn: choice.expiresOn);
      _toast('m1.detail.uploadedDone');
      await reload();
    } catch (e) {
      _toastFailure(e);
    } finally {
      if (mounted) setState(() => busyDocument = null);
    }
  }

  /// Téléchargement (tracé par le serveur), puis ouverture ; partage si aucune application ne l'ouvre.
  Future<void> _download(StudentDocument document) async {
    final d = M1Scope.of(context);
    setState(() => busyDocument = document.id);
    try {
      final file = await d.reviewDossier.download(document);
      final handle = await d.files.save(file);
      if (!await d.files.open(handle, file.contentType)) {
        _toast('m1.detail.noApp');
        await d.files.share(handle, file);
      }
    } catch (e) {
      _toastFailure(e);
    } finally {
      if (mounted) setState(() => busyDocument = null);
    }
  }

  Future<void> _edit(Future<void> Function() reload) async {
    final saved = await Navigator.pushNamed(context, '/admin/students/${widget.studentId}/edit');
    if (saved == true && mounted) await reload();
  }

  Future<void> _changeReferent(StudentAccount student, Future<void> Function() reload) async {
    final d = M1Scope.of(context);
    final saved = await showDialog<bool>(
      context: context,
      builder: (_) => ReferentDialog(student: student, staff: d.searchStaff, update: d.updateStudent),
    );
    if (saved != true || !mounted) return;
    _toast('m1.referent.saved');
    await reload();
  }

  @override
  Widget build(BuildContext context) {
    final d = M1Scope.of(context), manage = d.can(AdminPermission.studentManage);
    bool allowed(String path) => m1RouteAllowed(d.role, path, d.permissions);
    return M1AsyncView<StudentFile>(
      identity: widget.studentId,
      load: () => _load(d),
      builder: (context, file, reload) => RefreshIndicator(
        onRefresh: reload,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            _Identity(
              student: file.student,
              referent: _referent(context, file),
              invitation: InvitationStatus(
                status: file.student.accountStatus,
                invitedAt: file.student.invitedAt,
                resend: manage ? () => d.accountContacts.resendInvitation(AccountKind.student, widget.studentId) : null,
                onChanged: reload,
              ),
            ),
            PendingContactsCard(
              contacts: file.student.pending,
              verification: manage ? d.accountContacts.of(AccountKind.student, widget.studentId) : null,
              activated: file.student.accountStatus != AccountStatus.pending,
              onChanged: reload,
            ),
            if (_unqualifiedReferent(file) case final referent?)
              Card(
                key: const Key('referent-warning'),
                color: Theme.of(context).colorScheme.errorContainer,
                child: ListTile(
                  leading: const Icon(Icons.warning_amber_rounded),
                  title: Text(context.t('m1.referent.warning', {
                    'name': referent.fullName,
                    'category': file.student.licenseCategory,
                  })),
                ),
              ),
            const SizedBox(height: 8),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                if (allowed('/admin/students/${widget.studentId}/package'))
                  FilledButton.tonalIcon(
                    onPressed: () => Navigator.pushNamed(context, '/admin/students/${widget.studentId}/package'),
                    icon: const Icon(Icons.card_membership_outlined),
                    label: Text(context.t('m1.detail.package')),
                  ),
                if (manage)
                  OutlinedButton.icon(
                    onPressed: () => _edit(reload),
                    icon: const Icon(Icons.edit_outlined),
                    label: Text(context.t('m1.detail.edit')),
                  ),
                // Choisir un référent demande aussi l'annuaire des moniteurs.
                if (manage && (d.can(AdminPermission.staffRead) || d.can(AdminPermission.staffManage)))
                  OutlinedButton.icon(
                    onPressed: () => _changeReferent(file.student, reload),
                    icon: const Icon(Icons.person_pin_outlined),
                    label: Text(context.t('m1.referent.change')),
                  ),
                if (allowed('/admin/audit'))
                  OutlinedButton.icon(
                    onPressed: () => Navigator.pushNamed(
                      context,
                      '/admin/audit',
                      arguments: AuditFilter(entityId: widget.studentId),
                    ),
                    icon: const Icon(Icons.history_edu_outlined),
                    label: Text(context.t('m1.detail.audit')),
                  ),
                if (d.can(AdminPermission.accountManage))
                  AccountStatusButton(
                    userId: file.student.id,
                    name: file.student.fullName,
                    status: file.student.accountStatus,
                    onChanged: reload,
                  ),
              ],
            ),
            const SizedBox(height: 16),
            _Checklist(
              dossier: file.dossier,
              editable: manage,
              onAdd: busyDocument != null ? null : (type) => _upload(file.dossier, reload, type: type),
            ),
            const SizedBox(height: 16),
            Row(
              children: [
                Expanded(child: Text(context.t('m1.detail.sent'), style: Theme.of(context).textTheme.titleMedium)),
                busyDocument == _uploading
                    ? const SizedBox.square(dimension: 24, child: CircularProgressIndicator(strokeWidth: 2))
                    : !manage
                    ? const SizedBox.shrink()
                    : FilledButton.tonalIcon(
                        onPressed: busyDocument != null ? null : () => _upload(file.dossier, reload),
                        icon: const Icon(Icons.upload_file),
                        label: Text(context.t('m1.detail.addDocument')),
                      ),
              ],
            ),
            if (file.dossier.documents.isEmpty)
              EmptyView(context.t('m1.detail.noDocument'), icon: Icons.upload_file_outlined)
            else
              for (final doc in file.dossier.documents)
                _DocumentCard(
                  document: doc,
                  editable: manage,
                  busy: busyDocument == doc.id,
                  locked: busyDocument != null,
                  onValidate: () => _review(doc, reload, accept: true),
                  onReject: () => _review(doc, reload, accept: false),
                  onDownload: () => _download(doc),
                ),
            const SizedBox(height: 16),
            Text(
              context.t('m1.detail.auditNote'),
              style: Theme.of(context).textTheme.bodySmall,
            ),
          ],
        ),
      ),
    );
  }

  /// Référent qui n'enseigne pas la catégorie de l'élève, par exemple après un changement de
  /// catégorie : le serveur le garde, c'est au secrétariat d'en choisir un autre.
  static StaffMember? _unqualifiedReferent(StudentFile file) {
    final referent = file.instructors[file.student.referentInstructorId];
    return referent == null || referent.categories.contains(file.student.licenseCategory) ? null : referent;
  }

  static String _referent(BuildContext context, StudentFile file) {
    final id = file.student.referentInstructorId;
    if (id == null) return context.t('m1.detail.noReferent');
    return context.t('m1.detail.referent', {'name': file.instructors[id]?.fullName ?? context.t('m1.detail.referentUnknown')});
  }
}

class _Identity extends StatelessWidget {
  const _Identity({required this.student, required this.referent, required this.invitation});
  final StudentAccount student;
  final String referent;
  final Widget invitation;

  @override
  Widget build(BuildContext context) {
    final s = student, theme = Theme.of(context);
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Expanded(child: Text(s.fullName, style: theme.textTheme.titleLarge)),
                StudentStatusChip(s.studentStatus),
              ],
            ),
            const SizedBox(height: 8),
            _line(Icons.badge_outlined, context.t('m1.detail.identityLine', {'category': s.licenseCategory})),
            const SizedBox(height: 6),
            invitation,
            if (s.email != null) _line(Icons.alternate_email, s.email!),
            if (s.phone != null) _line(Icons.phone_outlined, s.phone!),
            _line(Icons.person_pin_outlined, referent),
          ],
        ),
      ),
    );
  }

  static Widget _line(IconData icon, String text) => Padding(
        padding: const EdgeInsets.only(top: 6),
        child: Row(children: [Icon(icon, size: 18), const SizedBox(width: 8), Expanded(child: Text(text))]),
      );
}

String checklistStatusLabel(BuildContext context, ChecklistStatus s) => context.t('m1.checklist.${s.name}');

/// Même vocabulaire que la liste du dossier (une pièce est « à vérifier », « validée »...).
String documentStatusLabel(BuildContext context, DocumentStatus s) => context.t('m1.checklist.${s.name}');

class _Checklist extends StatelessWidget {
  const _Checklist({required this.dossier, required this.editable, required this.onAdd});
  final Dossier dossier;
  final bool editable;

  /// Ajouter la pièce d'une ligne manquante, refusée ou expirée ; null pendant une autre action.
  final ValueChanged<DocumentType>? onAdd;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Card(
      child: Column(
        children: [
          ListTile(
            title: Text(context.t('m1.detail.dossier'), style: Theme.of(context).textTheme.titleMedium),
            trailing: Chip(
              label: Text(context.t(dossier.complete ? 'm1.detail.complete' : 'm1.detail.incomplete')),
              backgroundColor: dossier.complete ? scheme.primaryContainer : scheme.errorContainer,
            ),
          ),
          for (final item in dossier.checklist)
            ListTile(
              dense: true,
              leading: Icon(switch (item.status) {
                ChecklistStatus.validated => Icons.check_circle,
                ChecklistStatus.pending => Icons.hourglass_top,
                ChecklistStatus.missing => Icons.radio_button_unchecked,
                ChecklistStatus.rejected || ChecklistStatus.expired => Icons.error_outline,
              }, color: item.status == ChecklistStatus.validated ? scheme.primary : null),
              title: Text(item.label),
              subtitle: Text(context.t(item.required ? 'm1.detail.required' : 'm1.detail.optional')),
              trailing: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(checklistStatusLabel(context, item.status)),
                  if (editable && _needsFile(item.status))
                    IconButton(
                      tooltip: context.t('m1.detail.addItem', {'label': item.label}),
                      icon: const Icon(Icons.add_a_photo_outlined),
                      onPressed: onAdd == null ? null : () => onAdd!(item.type),
                    ),
                ],
              ),
            ),
        ],
      ),
    );
  }
}

bool _needsFile(ChecklistStatus s) =>
    s == ChecklistStatus.missing || s == ChecklistStatus.rejected || s == ChecklistStatus.expired;

class _DocumentCard extends StatelessWidget {
  const _DocumentCard({
    required this.document,
    required this.editable,
    required this.busy,
    required this.locked,
    required this.onValidate,
    required this.onReject,
    required this.onDownload,
  });
  final StudentDocument document;
  final bool editable, busy, locked;
  final VoidCallback onValidate, onReject, onDownload;

  @override
  Widget build(BuildContext context) {
    final doc = document;
    return Card(
      key: ValueKey('document-${doc.id}'),
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Expanded(child: Text(doc.typeLabel, style: Theme.of(context).textTheme.titleSmall)),
                Text(documentStatusLabel(context, doc.status)),
                IconButton(
                  tooltip: context.t('m1.detail.download', {'name': doc.fileName}),
                  icon: const Icon(Icons.download_outlined),
                  onPressed: locked ? null : onDownload,
                ),
              ],
            ),
            Text(context.t('m1.detail.docLine', {
              'file': doc.fileName,
              'size': '${(doc.sizeBytes / 1024).ceil()}',
              'date': formatDate(doc.uploadedAt),
            })),
            if (doc.expiresOn != null) Text(context.t('m1.detail.validUntil', {'date': formatDate(doc.expiresOn!)})),
            if (doc.rejectionReason != null)
              Text(context.t('m1.detail.rejectionReason', {'value': doc.rejectionReason!})),
            if (busy && doc.status != DocumentStatus.pending) const LinearProgressIndicator(),
            if (editable && doc.status == DocumentStatus.pending)
              Padding(
                padding: const EdgeInsets.only(top: 8),
                child: busy
                    ? const LinearProgressIndicator()
                    : Wrap(
                        spacing: 8,
                        children: [
                          FilledButton.icon(
                            onPressed: locked ? null : onValidate,
                            icon: const Icon(Icons.check),
                            label: Text(context.t('m1.detail.validate')),
                          ),
                          OutlinedButton.icon(
                            onPressed: locked ? null : onReject,
                            icon: const Icon(Icons.close),
                            label: Text(context.t('m1.detail.reject')),
                          ),
                        ],
                      ),
              ),
          ],
        ),
      ),
    );
  }
}

class _RejectDialog extends StatefulWidget {
  const _RejectDialog({required this.document});
  final StudentDocument document;

  @override
  State<_RejectDialog> createState() => _RejectDialogState();
}

class _RejectDialogState extends State<_RejectDialog> {
  final reason = TextEditingController();
  final form = GlobalKey<FormState>();

  @override
  void dispose() {
    reason.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
        title: Text(context.t('m1.reject.title', {'label': widget.document.typeLabel})),
        content: Form(
          key: form,
          child: TextFormField(
            controller: reason,
            autofocus: true,
            maxLength: 255,
            maxLines: 3,
            decoration: InputDecoration(label: FittedLabel(context.t('m1.reject.reason'))),
            validator: (v) => (v ?? '').trim().isEmpty ? context.t('m1.error.reasonRequired') : null,
          ),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: Text(context.t('m1.cancel'))),
          FilledButton(
            onPressed: () {
              if (form.currentState!.validate()) Navigator.pop(context, reason.text.trim());
            },
            child: Text(context.t('m1.reject.confirm')),
          ),
        ],
      );
}

typedef _UploadChoice = ({DocumentType type, DateTime? expiresOn, PickSource source});

String documentTypeLabel(BuildContext context, DocumentType t) => context.t('m1.documentType.${t.name}');

class _UploadDialog extends StatefulWidget {
  const _UploadDialog({required this.labels, this.initialType});

  /// Libellés de la liste du dossier (définis par l'école), sinon libellés par défaut.
  final Map<DocumentType, String> labels;
  final DocumentType? initialType;

  @override
  State<_UploadDialog> createState() => _UploadDialogState();
}

class _UploadDialogState extends State<_UploadDialog> {
  late DocumentType? type = widget.initialType;
  DateTime? expiresOn;

  void choose(PickSource source) {
    if (type == null) return;
    Navigator.pop<_UploadChoice>(
      context,
      (type: type!, expiresOn: type!.canExpire ? expiresOn : null, source: source),
    );
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
        title: Text(context.t('m1.detail.addDocument')),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            DropdownButtonFormField<DocumentType>(
              initialValue: type,
              isExpanded: true,
              decoration: InputDecoration(label: FittedLabel(context.t('m1.upload.type'))),
              items: [
                for (final t in DocumentType.values)
                  DropdownMenuItem(value: t, child: FittedLabel(widget.labels[t] ?? documentTypeLabel(context, t))),
              ],
              onChanged: (v) => setState(() => type = v),
            ),
            if (type?.canExpire ?? false)
              ListTile(
                contentPadding: EdgeInsets.zero,
                leading: const Icon(Icons.event_outlined),
                title: Text(expiresOn == null
                    ? context.t('m1.upload.validity')
                    : context.t('m1.detail.validUntil', {'date': formatDate(expiresOn!)})),
                trailing: TextButton(
                  onPressed: () async {
                    // Une pièce qui expire aujourd'hui est refusée par le serveur.
                    final today = DateUtils.dateOnly(DateTime.now());
                    final picked = await showDatePicker(
                      context: context,
                      initialDate: expiresOn ?? today.add(const Duration(days: 365)),
                      firstDate: today.add(const Duration(days: 1)),
                      lastDate: today.add(const Duration(days: 3650)),
                    );
                    if (picked != null) setState(() => expiresOn = picked);
                  },
                  child: Text(context.t('m1.choose')),
                ),
              ),
            const SizedBox(height: 8),
            Text(context.t('m1.upload.hint')),
          ],
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: Text(context.t('m1.cancel'))),
          OutlinedButton.icon(
            onPressed: type == null ? null : () => choose(PickSource.gallery),
            icon: const Icon(Icons.photo_library_outlined),
            label: Text(context.t('m1.upload.gallery')),
          ),
          FilledButton.icon(
            onPressed: type == null ? null : () => choose(PickSource.camera),
            icon: const Icon(Icons.photo_camera_outlined),
            label: Text(context.t('m1.upload.camera')),
          ),
        ],
      );
}
