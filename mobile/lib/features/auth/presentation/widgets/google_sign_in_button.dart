import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';

/// « ou », puis « Continuer avec Google » ; sous le formulaire de connexion et d'inscription.
class GoogleSignInButton extends StatelessWidget {
  const GoogleSignInButton({super.key, required this.onPressed});

  /// null : inactif pendant un envoi.
  final VoidCallback? onPressed;

  @override
  Widget build(BuildContext context) => Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Padding(
            padding: const EdgeInsets.symmetric(vertical: 12),
            child: Row(
              children: [
                const Expanded(child: Divider()),
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 12),
                  child: Text(context.t('m1.google.or')),
                ),
                const Expanded(child: Divider()),
              ],
            ),
          ),
          OutlinedButton.icon(
            key: const Key('google-sign-in'),
            onPressed: onPressed,
            icon: const Icon(Icons.account_circle_outlined),
            label: Text(context.t('m1.google.continue')),
          ),
        ],
      );
}

/// Message qui suit une connexion Google. [messenger] est lu avant l'appel : l'écran de connexion
/// disparaît dès que la session s'ouvre.
void showGoogleMessage(ScaffoldMessengerState messenger, String text) => messenger
  ..clearSnackBars()
  ..showSnackBar(SnackBar(content: Text(text)));
