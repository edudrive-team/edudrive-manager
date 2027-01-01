import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../domain/entities/login_outcome.dart';
import '../../domain/usecases/auth_usecases.dart';
import '../state/totp_enrollment_controller.dart';
import '../widgets/m1_widgets.dart';

/// Message du refus en cours, dans la langue de l'écran ; null s'il n'y en a pas.
String? _errorText(BuildContext context, TotpEnrollmentController c) =>
    c.failure != null ? failureMessage(context, c.failure) : c.error;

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
                title: Text(context.t('m1.totp.title')),
                automaticallyImplyLeading: false,
                actions: [
                  if (!locked)
                    TextButton(onPressed: widget.onCancel, child: Text(context.t('m1.cancel'))),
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
                            text: _errorText(context, controller) ?? context.t('m1.error.session'),
                            action: context.t('m1.totp.backToLogin'),
                            onPressed: widget.onCancel,
                          ),
                        EnrollmentPhase.failed => _Message(
                            icon: Icons.cloud_off_outlined,
                            text: _errorText(context, controller) ?? context.t('m1.totp.qrUnavailable'),
                            action: context.t('m1.retry'),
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
  Widget build(BuildContext context) => Column(
        children: [
          const CircularProgressIndicator(),
          const SizedBox(height: 16),
          Text(context.t('m1.totp.preparing')),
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
        Text(context.t('m1.totp.step1'), style: theme.textTheme.titleLarge),
        const SizedBox(height: 8),
        Text(context.t('m1.totp.step1Text')),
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
              semanticLabel: context.t('m1.totp.qrLabel'),
            ),
          ),
        ),
        const SizedBox(height: 16),
        Text(context.t('m1.totp.cantScan'), style: theme.textTheme.bodySmall),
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
              tooltip: context.t('m1.totp.copyKey'),
              icon: const Icon(Icons.copy),
              onPressed: () => _copy(context, enrollment.secret, context.t('m1.totp.keyCopied')),
            ),
          ],
        ),
        const Divider(height: 32),
        Text(context.t('m1.totp.step2'), style: theme.textTheme.titleLarge),
        const SizedBox(height: 8),
        TextField(
          key: const Key('totp-code'),
          controller: code,
          enabled: !controller.busy,
          keyboardType: TextInputType.number,
          autofillHints: const [AutofillHints.oneTimeCode],
          inputFormatters: [FilteringTextInputFormatter.digitsOnly, LengthLimitingTextInputFormatter(6)],
          decoration: InputDecoration(
            label: FittedLabel(context.t('m1.totp.codeLabel')),
            errorText: _errorText(context, controller),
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
              : Text(context.t('m1.totp.activate')),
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
        Text(context.t('m1.totp.enabled'), textAlign: TextAlign.center, style: theme.textTheme.titleLarge),
        const SizedBox(height: 16),
        Card(
          color: theme.colorScheme.errorContainer,
          child: Padding(
            padding: const EdgeInsets.all(12),
            child: Text(context.t('m1.totp.codesWarning')),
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
          onPressed: () => _copy(context, codes.join('\n'), context.t('m1.totp.codesCopied')),
          icon: const Icon(Icons.copy),
          label: Text(context.t('m1.totp.copyCodes')),
        ),
        const SizedBox(height: 8),
        CheckboxListTile(
          key: const Key('codes-saved'),
          value: controller.codesSaved,
          onChanged: controller.busy ? null : (v) => controller.codesSaved = v ?? false,
          title: Text(context.t('m1.totp.codesSaved')),
          controlAffinity: ListTileControlAffinity.leading,
        ),
        if (controller.error != null)
          Text(_errorText(context, controller)!, style: TextStyle(color: theme.colorScheme.error)),
        const SizedBox(height: 8),
        FilledButton(
          key: const Key('enter-app'),
          onPressed: controller.codesSaved && !controller.busy ? controller.finish : null,
          child: Text(context.t('m1.totp.enter')),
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
