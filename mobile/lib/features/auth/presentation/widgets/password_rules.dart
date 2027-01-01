import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../domain/usecases/auth_usecases.dart';

/// Règles du mot de passe (§3.1.1), cochées pendant la saisie. Le cas d'usage refuse l'envoi
/// tant qu'une règle manque, et le serveur vérifie à nouveau.
class PasswordRules extends StatelessWidget {
  const PasswordRules({super.key, required this.password});

  final TextEditingController password;

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: password,
        builder: (context, _) {
          final broken = brokenPasswordRules(password.text);
          final colors = Theme.of(context).colorScheme;
          return Column(
            children: [
              for (final rule in PasswordRule.values)
                // La limite technique n'intéresse que celui qui la dépasse.
                if (rule != PasswordRule.maxBytes || broken.contains(rule))
                  Padding(
                    key: Key('rule-${rule.name}-${broken.contains(rule) ? 'missing' : 'ok'}'),
                    padding: const EdgeInsets.only(top: 6),
                    child: Row(
                      children: [
                        Icon(
                          broken.contains(rule) ? Icons.radio_button_unchecked : Icons.check_circle,
                          size: 18,
                          semanticLabel: context.t(broken.contains(rule) ? 'm1.password.missing' : 'm1.password.ok'),
                          color: broken.contains(rule) ? colors.outline : colors.primary,
                        ),
                        const SizedBox(width: 8),
                        Expanded(child: Text(context.t('m1.password.${rule.name}'))),
                      ],
                    ),
                  ),
            ],
          );
        },
      );
}
