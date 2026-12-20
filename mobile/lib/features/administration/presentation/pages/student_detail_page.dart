import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/routing/m1_routes.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/accounts.dart';
import '../../domain/entities/audit.dart';
import '../../domain/entities/documents.dart';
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
  /// Pièce en cours de validation ou de refus : ses boutons sont bloqués.
  String? busyDocument;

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
            _Checklist(dossier: file.dossier),
            const SizedBox(height: 16),
            Text('Pièces envoyées', style: Theme.of(context).textTheme.titleMedium),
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
  const _Checklist({required this.dossier});
  final Dossier dossier;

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
              trailing: Text(checklistStatusLabel(item.status)),
            ),
        ],
      ),
    );
  }
}

class _DocumentCard extends StatelessWidget {
  const _DocumentCard({
    required this.document,
    required this.busy,
    required this.locked,
    required this.onValidate,
    required this.onReject,
  });
  final StudentDocument document;
  final bool busy, locked;
  final VoidCallback onValidate, onReject;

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
              ],
            ),
            Text('${doc.fileName} · ${(doc.sizeBytes / 1024).ceil()} Ko · envoyée le ${formatDate(doc.uploadedAt)}'),
            if (doc.expiresOn != null) Text('Valable jusqu’au ${formatDate(doc.expiresOn!)}'),
            if (doc.rejectionReason != null) Text('Motif du refus : ${doc.rejectionReason}'),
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
