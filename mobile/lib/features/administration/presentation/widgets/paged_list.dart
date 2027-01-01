import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../state/paged_controller.dart';

/// Attente, erreur avec nouvel essai, liste vide, puis liste qui charge la suite en défilant.
class PagedList<T> extends StatelessWidget {
  const PagedList({super.key, required this.controller, required this.empty, required this.itemBuilder});
  final PagedController<T> controller;
  final String empty;
  final Widget Function(BuildContext context, T item) itemBuilder;

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) {
          final c = controller;
          if (c.loading) return Center(child: CircularProgressIndicator(semanticsLabel: context.t('m1.loading')));
          if (c.error != null && c.items.isEmpty) return FailureView(error: c.error!, onRetry: c.reload);
          if (c.items.isEmpty) return EmptyView(empty);
          return RefreshIndicator(
            onRefresh: c.reload,
            child: NotificationListener<ScrollNotification>(
              onNotification: (n) {
                if (n.metrics.extentAfter < 200 && c.error == null) c.loadMore();
                return false;
              },
              child: ListView.separated(
                itemCount: c.items.length + (c.hasMore ? 1 : 0),
                separatorBuilder: (_, _) => const Divider(height: 1),
                itemBuilder: (context, i) => i < c.items.length
                    ? itemBuilder(context, c.items[i])
                    : Padding(
                        padding: const EdgeInsets.all(16),
                        child: Center(
                          child: c.loadingMore
                              ? const CircularProgressIndicator()
                              : TextButton(
                                  onPressed: c.loadMore,
                                  child: Text(c.error == null ? '…' : failureMessage(context, c.error)),
                                ),
                        ),
                      ),
              ),
            ),
          );
        },
      );
}
