import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../domain/entities/login_outcome.dart';
import '../../domain/usecases/auth_usecases.dart';
import '../state/totp_enrollment_controller.dart';

/// Première connexion d'un administrateur : activer la double authentification.
///
/// 1. scanner le QR code (ou saisir la clé) dans une application d'authentification ;
/// 2. saisir le premier code à 6 chiffres ;
/// 3. noter les 10 codes de secours, affichés une seule fois, puis entrer dans l'application.
///
/// [onCancel] ramène à l'écran de connexion (abandon ou jeton expiré). La session est ouverte
/// par [EnrollTotp.finish] : l'application réagit alors à `AuthRepository.sessionChanges`.
class TotpEnrollmentPage extends StatefulWidget {
  const TotpEnrollmentPage({
    super.key,
    required this.challenge,
    required this.enrollTotp,
    required this.onCancel,
    this.clock,
  });

  final MfaChallenge challenge;
  final EnrollTotp enrollTotp;
  final VoidCallback onCancel;
  final DateTime Function()? clock;

  @override
  State<TotpEnrollmentPage> createState() => _TotpEnrollmentPageState();
}

class _TotpEnrollmentPageState extends State<TotpEnrollmentPage> {
  late final TotpEnrollmentController controller = TotpEnrollmentController(
    challenge: widget.challenge,
    enrollTotp: widget.enrollTotp,
    clock: widget.clock,
  );
  final code = TextEditingController();

  @override
  void initState() {
    super.initState();
    controller.start();
  }

  @override
  void dispose() {
    controller.dispose();
    code.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) {
          final phase = controller.phase;
          // Codes de secours : on ne quitte pas l'écran sans les avoir confirmés.
          final locked = phase == EnrollmentPhase.recoveryCodes || phase == EnrollmentPhase.done;
          return PopScope(
            canPop: !locked,
            child: Scaffold(
              appBar: AppBar(
                title: const Text('Double authentification'),
                automaticallyImplyLeading: false,
                actions: [
                  if (!locked)
                    TextButton(onPressed: widget.onCancel, child: const Text('Annuler')),
                ],
              ),
              body: SafeArea(
                child: Center(
                  child: SingleChildScrollView(
                    padding: const EdgeInsets.all(24),
                    child: ConstrainedBox(
                      constraints: const BoxConstraints(maxWidth: 460),
                      child: switch (phase) {
                        EnrollmentPhase.loading => const _Loading(),
                        EnrollmentPhase.scan => _ScanStep(controller: controller, code: code),
                        EnrollmentPhase.recoveryCodes || EnrollmentPhase.done => _CodesStep(controller: controller),
                        EnrollmentPhase.expired => _Message(
                            icon: Icons.timer_off_outlined,
                            text: controller.error ?? 'Session expirée : reconnectez-vous.',
                            action: 'Retour à la connexion',
                            onPressed: widget.onCancel,
                          ),
                        EnrollmentPhase.failed => _Message(
                            icon: Icons.cloud_off_outlined,
                            text: controller.error ?? 'QR code indisponible.',
                            action: 'Réessayer',
                            onPressed: controller.start,
                          ),
                      },
                    ),
                  ),
                ),
              ),
            ),
          );
        },
      );
}

class _Loading extends StatelessWidget {
  const _Loading();

  @override
  Widget build(BuildContext context) => const Column(
        children: [
          CircularProgressIndicator(),
          SizedBox(height: 16),
          Text('Préparation du QR code…'),
        ],
      );
}

class _ScanStep extends StatelessWidget {
  const _ScanStep({required this.controller, required this.code});

  final TotpEnrollmentController controller;
  final TextEditingController code;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final enrollment = controller.enrollment!;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text('Étape 1 sur 2 : scanner le QR code', style: theme.textTheme.titleLarge),
        const SizedBox(height: 8),
        const Text(
          'Le compte administrateur exige une double authentification. Ouvrez une application '
          'd\'authentification (Google Authenticator, Microsoft Authenticator…) et scannez ce code.',
        ),
        const SizedBox(height: 16),
        Center(
          child: Container(
            color: Colors.white, // QR code lisible même en thème sombre
            padding: const EdgeInsets.all(12),
            child: Image.memory(
              enrollment.qrCodePng,
              key: const Key('totp-qr'),
              width: 220,
              height: 220,
              filterQuality: FilterQuality.none,
              semanticLabel: 'QR code d\'activation',
            ),
          ),
        ),
        const SizedBox(height: 16),
        Text('Impossible de scanner ? Saisissez cette clé :', style: theme.textTheme.bodySmall),
        Row(
          children: [
            Expanded(
              child: SelectableText(
                controller.groupedSecret,
                key: const Key('totp-secret'),
                style: theme.textTheme.titleMedium?.copyWith(fontFamily: 'monospace', letterSpacing: 1.5),
              ),
            ),
            IconButton(
              tooltip: 'Copier la clé',
              icon: const Icon(Icons.copy),
              onPressed: () => _copy(context, enrollment.secret, 'Clé copiée'),
            ),
          ],
        ),
        const Divider(height: 32),
        Text('Étape 2 sur 2 : saisir le code affiché', style: theme.textTheme.titleLarge),
        const SizedBox(height: 8),
        TextField(
          key: const Key('totp-code'),
          controller: code,
          enabled: !controller.busy,
          keyboardType: TextInputType.number,
          autofillHints: const [AutofillHints.oneTimeCode],
          inputFormatters: [FilteringTextInputFormatter.digitsOnly, LengthLimitingTextInputFormatter(6)],
          decoration: InputDecoration(
            labelText: 'Code à 6 chiffres',
            errorText: controller.error,
            border: const OutlineInputBorder(),
          ),
          onSubmitted: (_) => controller.confirm(code.text),
        ),
        const SizedBox(height: 16),
        FilledButton(
          key: const Key('totp-confirm'),
          onPressed: controller.busy ? null : () => controller.confirm(code.text),
          child: controller.busy
              ? const SizedBox.square(dimension: 20, child: CircularProgressIndicator(strokeWidth: 2))
              : const Text('Activer'),
        ),
      ],
    );
  }
}

class _CodesStep extends StatelessWidget {
  const _CodesStep({required this.controller});

  final TotpEnrollmentController controller;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final codes = controller.recoveryCodes;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Icon(Icons.verified_user_outlined, size: 48, color: theme.colorScheme.primary),
        const SizedBox(height: 8),
        Text('Double authentification activée', textAlign: TextAlign.center, style: theme.textTheme.titleLarge),
        const SizedBox(height: 16),
        Card(
          color: theme.colorScheme.errorContainer,
          child: const Padding(
            padding: EdgeInsets.all(12),
            child: Text(
              'Notez ces codes de secours et gardez-les en lieu sûr. Ils ne seront plus affichés. '
              'Chaque code sert une seule fois si vous perdez votre téléphone.',
            ),
          ),
        ),
        const SizedBox(height: 16),
        Wrap(
          key: const Key('recovery-codes'),
          alignment: WrapAlignment.center,
          spacing: 12,
          runSpacing: 8,
          children: [
            for (final c in codes)
              Chip(label: SelectableText(c, style: const TextStyle(fontFamily: 'monospace', fontSize: 16))),
          ],
        ),
        const SizedBox(height: 8),
        OutlinedButton.icon(
          onPressed: () => _copy(context, codes.join('\n'), 'Codes copiés'),
          icon: const Icon(Icons.copy),
          label: const Text('Copier les codes'),
        ),
        const SizedBox(height: 8),
        CheckboxListTile(
          key: const Key('codes-saved'),
          value: controller.codesSaved,
          onChanged: controller.busy ? null : (v) => controller.codesSaved = v ?? false,
          title: const Text('J\'ai conservé mes codes de secours'),
          controlAffinity: ListTileControlAffinity.leading,
        ),
        if (controller.error != null)
          Text(controller.error!, style: TextStyle(color: theme.colorScheme.error)),
        const SizedBox(height: 8),
        FilledButton(
          key: const Key('enter-app'),
          onPressed: controller.codesSaved && !controller.busy ? controller.finish : null,
          child: const Text('Accéder à l\'application'),
        ),
      ],
    );
  }
}

class _Message extends StatelessWidget {
  const _Message({required this.icon, required this.text, required this.action, required this.onPressed});

  final IconData icon;
  final String text;
  final String action;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) => Column(
        children: [
          Icon(icon, size: 48),
          const SizedBox(height: 16),
          Text(text, textAlign: TextAlign.center),
          const SizedBox(height: 16),
          FilledButton(onPressed: onPressed, child: Text(action)),
        ],
      );
}

void _copy(BuildContext context, String text, String message) {
  Clipboard.setData(ClipboardData(text: text));
  ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message)));
}
