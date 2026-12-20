import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/routing/m1_routes.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/accounts.dart';
import '../../domain/entities/audit.dart';
import '../../domain/entities/documents.dart';
import '../../domain/repositories/document_files.dart';
import '../widgets/student_labels.dart';

typedef StudentFile = ({StudentAccount student, Dossier dossier, Map<String, String> instructors});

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
  static Future<Map<String, String>> _instructors(M1Dependencies d) async {
    try {
      final page = await d.searchStaff(role: UserRole.instructor, size: 100);
      return {for (final m in page.items) m.id: m.fullName};
    } catch (_) {
      return const {};
    }
  }

  Future<void> _review(StudentDocument document, Future<void> Function() reload, {required bool accept}) async {
    final d = M1Scope.of(context), messenger = ScaffoldMessenger.of(context);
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
      messenger.showSnackBar(SnackBar(content: Text(accept ? 'Pièce validée.' : 'Pièce refusée.')));
      await reload();
    } catch (e) {
      messenger.showSnackBar(SnackBar(content: Text(failureMessage(e))));
    } finally {
      if (mounted) setState(() => busyDocument = null);
    }
  }

  /// Envoi d'une pièce au nom de l'élève : type, date d'expiration (certificat médical), puis photo.
  Future<void> _upload(Dossier dossier, Future<void> Function() reload, {DocumentType? type}) async {
    final d = M1Scope.of(context), messenger = ScaffoldMessenger.of(context);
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
      messenger.showSnackBar(const SnackBar(content: Text('Pièce envoyée.')));
      await reload();
    } catch (e) {
      messenger.showSnackBar(SnackBar(content: Text(failureMessage(e))));
    } finally {
      if (mounted) setState(() => busyDocument = null);
    }
  }

  /// Téléchargement (tracé par le serveur), puis ouverture ; partage si aucune application ne l'ouvre.
  Future<void> _download(StudentDocument document) async {
    final d = M1Scope.of(context), messenger = ScaffoldMessenger.of(context);
    setState(() => busyDocument = document.id);
    try {
      final file = await d.reviewDossier.download(document);
      final handle = await d.files.save(file);
      if (!await d.files.open(handle, file.contentType)) {
        messenger.showSnackBar(const SnackBar(content: Text('Aucune application pour ouvrir ce fichier : partage proposé.')));
        await d.files.share(handle, file);
      }
    } catch (e) {
      messenger.showSnackBar(SnackBar(content: Text(failureMessage(e))));
    } finally {
      if (mounted) setState(() => busyDocument = null);
    }
  }

  @override
  Widget build(BuildContext context) {
    final d = M1Scope.of(context);
    return M1AsyncView<StudentFile>(
      identity: widget.studentId,
      load: () => _load(d),
      builder: (context, file, reload) => RefreshIndicator(
        onRefresh: reload,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            _Identity(student: file.student, referent: _referent(file)),
            const SizedBox(height: 8),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                FilledButton.tonalIcon(
                  onPressed: () => Navigator.pushNamed(context, '/admin/students/${widget.studentId}/package'),
                  icon: const Icon(Icons.card_membership_outlined),
                  label: const Text('Forfait'),
                ),
                // Journal d'audit : administrateur seulement.
                if (m1RouteAllowed(d.role, '/admin/audit'))
                  OutlinedButton.icon(
                    onPressed: () => Navigator.pushNamed(
                      context,
                      '/admin/audit',
                      arguments: AuditFilter(entityId: widget.studentId),
                    ),
                    icon: const Icon(Icons.history_edu_outlined),
                    label: const Text('Journal de cet élève'),
                  ),
              ],
            ),
            const SizedBox(height: 16),
            _Checklist(
              dossier: file.dossier,
              onAdd: busyDocument != null ? null : (type) => _upload(file.dossier, reload, type: type),
            ),
            const SizedBox(height: 16),
            Row(
              children: [
                Expanded(child: Text('Pièces envoyées', style: Theme.of(context).textTheme.titleMedium)),
                busyDocument == _uploading
                    ? const SizedBox.square(dimension: 24, child: CircularProgressIndicator(strokeWidth: 2))
                    : FilledButton.tonalIcon(
                        onPressed: busyDocument != null ? null : () => _upload(file.dossier, reload),
                        icon: const Icon(Icons.upload_file),
                        label: const Text('Ajouter une pièce'),
                      ),
              ],
            ),
            if (file.dossier.documents.isEmpty)
              const EmptyView('Aucune pièce envoyée.', icon: Icons.upload_file_outlined)
            else
              for (final doc in file.dossier.documents)
                _DocumentCard(
                  document: doc,
                  busy: busyDocument == doc.id,
                  locked: busyDocument != null,
                  onValidate: () => _review(doc, reload, accept: true),
                  onReject: () => _review(doc, reload, accept: false),
                  onDownload: () => _download(doc),
                ),
            const SizedBox(height: 16),
            Text(
              'La consultation de ce dossier est enregistrée dans le journal d’audit.',
              style: Theme.of(context).textTheme.bodySmall,
            ),
          ],
        ),
      ),
    );
  }

  static String _referent(StudentFile file) {
    final id = file.student.referentInstructorId;
    if (id == null) return 'Aucun moniteur référent';
    return 'Référent : ${file.instructors[id] ?? 'moniteur désigné'}';
  }
}

class _Identity extends StatelessWidget {
  const _Identity({required this.student, required this.referent});
  final StudentAccount student;
  final String referent;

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
            Text('Permis ${s.licenseCategory} · ${accountStatusLabel(s.accountStatus)}'),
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

String checklistStatusLabel(ChecklistStatus s) => switch (s) {
      ChecklistStatus.missing => 'Manquante',
      ChecklistStatus.pending => 'À vérifier',
      ChecklistStatus.validated => 'Validée',
      ChecklistStatus.rejected => 'Refusée',
      ChecklistStatus.expired => 'Expirée',
    };

String documentStatusLabel(DocumentStatus s) => switch (s) {
      DocumentStatus.pending => 'À vérifier',
      DocumentStatus.validated => 'Validée',
      DocumentStatus.rejected => 'Refusée',
      DocumentStatus.expired => 'Expirée',
    };

class _Checklist extends StatelessWidget {
  const _Checklist({required this.dossier, required this.onAdd});
  final Dossier dossier;

  /// Ajouter la pièce d'une ligne manquante, refusée ou expirée ; null pendant une autre action.
  final ValueChanged<DocumentType>? onAdd;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Card(
      child: Column(
        children: [
          ListTile(
            title: Text('Dossier', style: Theme.of(context).textTheme.titleMedium),
            trailing: Chip(
              label: Text(dossier.complete ? 'Complet' : 'Incomplet'),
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
              subtitle: Text(item.required ? 'Obligatoire' : 'Facultative'),
              trailing: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(checklistStatusLabel(item.status)),
                  if (_needsFile(item.status))
                    IconButton(
                      tooltip: 'Ajouter : ${item.label}',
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
    required this.busy,
    required this.locked,
    required this.onValidate,
    required this.onReject,
    required this.onDownload,
  });
  final StudentDocument document;
  final bool busy, locked;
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
                Text(documentStatusLabel(doc.status)),
                IconButton(
                  tooltip: 'Télécharger : ${doc.fileName}',
                  icon: const Icon(Icons.download_outlined),
                  onPressed: locked ? null : onDownload,
                ),
              ],
            ),
            Text('${doc.fileName} · ${(doc.sizeBytes / 1024).ceil()} Ko · envoyée le ${formatDate(doc.uploadedAt)}'),
            if (doc.expiresOn != null) Text('Valable jusqu’au ${formatDate(doc.expiresOn!)}'),
            if (doc.rejectionReason != null) Text('Motif du refus : ${doc.rejectionReason}'),
            if (busy && doc.status != DocumentStatus.pending) const LinearProgressIndicator(),
            if (doc.status == DocumentStatus.pending)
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
                            label: const Text('Valider'),
                          ),
                          OutlinedButton.icon(
                            onPressed: locked ? null : onReject,
                            icon: const Icon(Icons.close),
                            label: const Text('Refuser'),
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
        title: Text('Refuser : ${widget.document.typeLabel}'),
        content: Form(
          key: form,
          child: TextFormField(
            controller: reason,
            autofocus: true,
            maxLength: 500,
            maxLines: 3,
            decoration: const InputDecoration(labelText: 'Motif du refus (communiqué à l’élève)'),
            validator: (v) => (v ?? '').trim().isEmpty ? 'Motif obligatoire.' : null,
          ),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Annuler')),
          FilledButton(
            onPressed: () {
              if (form.currentState!.validate()) Navigator.pop(context, reason.text.trim());
            },
            child: const Text('Refuser la pièce'),
          ),
        ],
      );
}

typedef _UploadChoice = ({DocumentType type, DateTime? expiresOn, PickSource source});

String documentTypeLabel(DocumentType t) => switch (t) {
      DocumentType.nationalId => 'Pièce d’identité',
      DocumentType.idPhoto => 'Photo d’identité',
      DocumentType.medicalCertificate => 'Certificat médical',
      DocumentType.proofOfAddress => 'Justificatif de domicile',
      DocumentType.other => 'Autre document',
    };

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
        title: const Text('Ajouter une pièce'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            DropdownButtonFormField<DocumentType>(
              initialValue: type,
              isExpanded: true,
              decoration: const InputDecoration(labelText: 'Type de pièce'),
              items: [
                for (final t in DocumentType.values)
                  DropdownMenuItem(value: t, child: Text(widget.labels[t] ?? documentTypeLabel(t))),
              ],
              onChanged: (v) => setState(() => type = v),
            ),
            if (type?.canExpire ?? false)
              ListTile(
                contentPadding: EdgeInsets.zero,
                leading: const Icon(Icons.event_outlined),
                title: Text(expiresOn == null ? 'Date de validité (facultative)' : 'Valable jusqu’au ${formatDate(expiresOn!)}'),
                trailing: TextButton(
                  onPressed: () async {
                    final today = DateUtils.dateOnly(DateTime.now());
                    final picked = await showDatePicker(
                      context: context,
                      initialDate: expiresOn ?? today.add(const Duration(days: 365)),
                      firstDate: today,
                      lastDate: today.add(const Duration(days: 3650)),
                    );
                    if (picked != null) setState(() => expiresOn = picked);
                  },
                  child: const Text('Choisir'),
                ),
              ),
            const SizedBox(height: 8),
            const Text('Photo nette de la pièce entière, JPEG ou PNG, 5 Mo au maximum.'),
          ],
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Annuler')),
          OutlinedButton.icon(
            onPressed: type == null ? null : () => choose(PickSource.gallery),
            icon: const Icon(Icons.photo_library_outlined),
            label: const Text('Galerie'),
          ),
          FilledButton.icon(
            onPressed: type == null ? null : () => choose(PickSource.camera),
            icon: const Icon(Icons.photo_camera_outlined),
            label: const Text('Photographier'),
          ),
        ],
      );
}
