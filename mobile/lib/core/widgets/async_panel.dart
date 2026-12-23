import 'package:material_ui/material_ui.dart';

import '../config/resource_directory.dart';
import '../errors/api_failure.dart';
import '../localization/app_strings.dart';
import '../../features/booking/presentation/state/async_controller.dart';

String failureKey(Object? error) => error is ApiFailure
    ? error.messageKey
    : error is DirectoryUnavailable
    ? 'directoryUnavailable'
    : 'unexpectedError';

class ErrorPanel extends StatelessWidget {
  const ErrorPanel({
    super.key,
    required this.error,
    this.retry,
    this.messageKey,
  });
  final Object error;
  final String? messageKey;
  final VoidCallback? retry;
  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.all(24),
    child: Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        const Icon(Icons.info_outline, size: 32),
        const SizedBox(height: 12),
        Text(
          context.t(messageKey ?? failureKey(error)),
          textAlign: TextAlign.center,
        ),
        if (retry != null)
          Padding(
            padding: const EdgeInsets.only(top: 12),
            child: OutlinedButton.icon(
              onPressed: retry,
              icon: const Icon(Icons.refresh),
              label: Text(context.t('retry')),
            ),
          ),
      ],
    ),
  );
}

class AsyncPanel<T> extends StatefulWidget {
  const AsyncPanel({
    super.key,
    required this.load,
    required this.builder,
    this.identity = '',
    this.revision = 0,
  });
  final Future<T> Function() load;
  final Widget Function(T) builder;
  final Object identity;
  final int revision;
  @override
  State<AsyncPanel<T>> createState() => _AsyncPanelState<T>();
}

class _AsyncPanelState<T> extends State<AsyncPanel<T>> {
  final controller = AsyncController<T>();
  @override
  void initState() {
    super.initState();
    controller.addListener(_changed);
    controller.load(widget.load);
  }

  void _changed() {
    if (mounted) setState(() {});
  }

  @override
  void didUpdateWidget(covariant AsyncPanel<T> old) {
    super.didUpdateWidget(old);
    if (old.identity != widget.identity || old.revision != widget.revision) {
      controller.load(widget.load);
    }
  }

  @override
  void dispose() {
    controller.removeListener(_changed);
    controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    if (controller.loading) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(32),
          child: CircularProgressIndicator(
            semanticsLabel: context.t('loading'),
          ),
        ),
      );
    }
    if (controller.error != null) {
      return Center(
        child: ErrorPanel(
          error: controller.error!,
          retry: () => controller.load(widget.load),
        ),
      );
    }
    if (controller.data == null) return const SizedBox.shrink();
    return widget.builder(controller.data as T);
  }
}
