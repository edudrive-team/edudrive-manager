import 'package:material_ui/material_ui.dart';

import '../../features/auth/domain/entities/login_outcome.dart';
import '../../features/auth/domain/entities/failure.dart';
import '../../features/auth/domain/repositories/auth_repository.dart';

/// Le formulaire délègue toute vérification des identifiants et du second facteur à M1.
class AccountLogin extends StatefulWidget {
  const AccountLogin(this.auth, {super.key});
  final AuthRepository auth;
  @override
  State<AccountLogin> createState() => _AccountLoginState();
}

class _AccountLoginState extends State<AccountLogin> {
  final identifier = TextEditingController(), secret = TextEditingController();
  MfaChallenge? challenge;
  String? error;
  bool busy = false;
  Future<void> submit() async {
    if (busy) return;
    setState(() {
      busy = true;
      error = null;
    });
    try {
      if (challenge != null) {
        await widget.auth.verifySecondFactor(
          challengeToken: challenge!.token,
          code: secret.text.trim(),
        );
      } else {
        final outcome = await widget.auth.login(
          identifier: identifier.text.trim(),
          password: secret.text,
        );
        if (outcome is SecondFactorRequired && mounted) {
          secret.clear();
          if (outcome.challenge.step == SecondFactorStep.enrollment) {
            error = 'Activez votre second facteur dans l’espace M1.';
          } else {
            challenge = outcome.challenge;
          }
        }
      }
    } on DomainFailure catch (e) {
      error = e.message;
    } catch (_) {
      error = 'Connexion indisponible.';
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  void dispose() {
    identifier.dispose();
    secret.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('EduDrive Manager')),
    body: Center(
      child: SingleChildScrollView(
        padding: const EdgeInsets.all(24),
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 420),
          child: Column(
            children: [
              if (challenge == null)
                TextField(
                  controller: identifier,
                  decoration: const InputDecoration(labelText: 'Identifiant'),
                ),
              TextField(
                controller: secret,
                obscureText: true,
                decoration: InputDecoration(
                  labelText: challenge == null
                      ? 'Mot de passe'
                      : 'Code de vérification',
                ),
                onSubmitted: (_) => submit(),
              ),
              if (error != null) Text(error!),
              const SizedBox(height: 16),
              FilledButton(
                onPressed: busy ? null : submit,
                child: const Text('Se connecter'),
              ),
            ],
          ),
        ),
      ),
    ),
  );
}
