import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../domain/repositories/biometrics.dart';
import '../state/biometric_controller.dart';

BiometricPrompt biometricPrompt(BuildContext context, String reasonKey) => (
      title: context.t('m1.biometric.title'),
      reason: context.t(reasonKey),
      cancel: context.t('m1.cancel'),
    );

/// Avant la connexion : demande l'empreinte ou le visage si la session est verrouillée, puis
/// affiche [login] en cas d'échec ou d'annulation.
class BiometricGate extends StatefulWidget {
  const BiometricGate({super.key, required this.controller, required this.login});
  final BiometricController controller;
  final Widget login;

  @override
  State<BiometricGate> createState() => _BiometricGateState();
}

class _BiometricGateState extends State<BiometricGate> {
  @override
  void initState() {
    super.initState();
    if (widget.controller.locked) WidgetsBinding.instance.addPostFrameCallback((_) => _unlock());
  }

  Future<void> _unlock() async {
    if (!mounted) return;
    final opened = await widget.controller.unlock(biometricPrompt(context, 'm1.biometric.unlockReason'));
    final failure = widget.controller.failure;
    if (opened || failure == null || !mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(context.t('m1.biometric.failure.${failure.name}'))),
    );
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: widget.controller,
        builder: (context, _) => widget.controller.locked
            ? Scaffold(
                body: Center(
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      const Icon(Icons.fingerprint, size: 72),
                      const SizedBox(height: 16),
                      Text(context.t('m1.biometric.unlocking')),
                    ],
                  ),
                ),
              )
            : widget.login,
      );
}

/// Après la première connexion : propose l'activation sous l'application, sans bloquer l'écran.
///
/// Placé au-dessus du Navigator : pas de composant qui a besoin d'un Overlay ici.
class BiometricOffer extends StatelessWidget {
  const BiometricOffer({super.key, required this.controller, required this.child});
  final BiometricController controller;
  final Widget child;

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        child: child,
        builder: (context, child) => Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Expanded(child: child!),
            if (controller.offering)
              Material(
                key: const Key('biometric-offer'),
                color: Theme.of(context).colorScheme.secondaryContainer,
                child: SafeArea(
                  top: false,
                  child: Padding(
                    padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(context.t('m1.biometric.offer')),
                        Wrap(
                          spacing: 8,
                          children: [
                            FilledButton(
                              onPressed: controller.busy
                                  ? null
                                  : () => controller.enable(biometricPrompt(context, 'm1.biometric.enableReason')),
                              child: Text(context.t('m1.biometric.enable')),
                            ),
                            TextButton(
                              onPressed: controller.busy ? null : controller.dismissOffer,
                              child: Text(context.t('m1.biometric.later')),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ),
              ),
          ],
        ),
      );
}
