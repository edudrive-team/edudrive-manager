import 'package:material_ui/material_ui.dart';

import '../errors/api_failure.dart';
import '../localization/app_strings.dart';
import 'async_panel.dart';

Future<T?> showCommand<T>(
  BuildContext context, {
  required String title,
  required Widget Function(BuildContext, bool locked) fields,
  required Future<T> Function() Function() prepare,
  String confirmKey = 'confirm',
  bool canRetry = true,
}) async {
  final route = DialogRoute<T>(
    context: context,
    barrierDismissible: false,
    builder: (context) => _CommandDialog<T>(
      title: title,
      fields: fields,
      prepare: prepare,
      confirmKey: confirmKey,
      canRetry: canRetry,
    ),
  );
  final result = await Navigator.of(context, rootNavigator: true).push(route);
  // Le contrôleur du formulaire reste vivant pendant toute l'animation de fermeture.
  await route.completed;
  return result;
}

class _CommandDialog<T> extends StatefulWidget {
  const _CommandDialog({
    required this.title,
    required this.fields,
    required this.prepare,
    required this.confirmKey,
    required this.canRetry,
  });
  final String title, confirmKey;
  final bool canRetry;
  final Widget Function(BuildContext, bool) fields;
  final Future<T> Function() Function() prepare;
  @override
  State<_CommandDialog<T>> createState() => _CommandDialogState<T>();
}

class _CommandDialogState<T> extends State<_CommandDialog<T>> {
  final form = GlobalKey<FormState>();
  bool busy = false;
  Object? error;
  Future<T> Function()? operation;
  Future<void> submit() async {
    if (busy || !(form.currentState?.validate() ?? false)) return;
    setState(() {
      busy = true;
      error = null;
    });
    try {
      operation ??= widget.prepare();
      final result = await operation!();
      if (!mounted) return;
      Navigator.pop(context, result);
    } catch (failure) {
      if (mounted) {
        setState(() {
          error = failure;
          busy = false;
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) => PopScope(
    canPop: !busy,
    child: AlertDialog(
      title: Text(widget.title),
      content: SizedBox(
        width: 480,
        child: SingleChildScrollView(
          child: Form(
            key: form,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                widget.fields(context, operation != null || busy),
                if (error != null)
                  ErrorPanel(
                    error: error!,
                    messageKey:
                        !widget.canRetry &&
                            error is ApiFailure &&
                            (error as ApiFailure).uncertain
                        ? 'uncertainUnkeyed'
                        : null,
                  ),
                if (busy) const LinearProgressIndicator(),
              ],
            ),
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: busy ? null : () => Navigator.pop(context),
          child: Text(context.t('close')),
        ),
        if (error == null ||
            (widget.canRetry &&
                (error is! ApiFailure || !(error as ApiFailure).stale)))
          FilledButton(
            onPressed: busy ? null : submit,
            child: Text(context.t(error == null ? widget.confirmKey : 'retry')),
          ),
      ],
    ),
  );
}

String? requiredText(BuildContext context, String? value) =>
    value == null || value.trim().isEmpty ? context.t('required') : null;
