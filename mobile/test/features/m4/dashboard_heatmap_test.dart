import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:edudrive_mobile/features/dashboard/presentation/pages/dashboard_page.dart';

void main() {
  testWidgets('heatmap displays lesson counts for local time slots', (tester) async {
    await tester.pumpWidget(const MaterialApp(
      home: Scaffold(body: DashboardHeatmap(slots: [
        {'dayOfWeek': 1, 'hour': 9, 'lessons': 3},
      ])),
    ));
    expect(find.text('Lesson starts by hour'), findsOneWidget);
    final tooltip = find.byWidgetPredicate(
      (widget) => widget is Tooltip && (widget.message?.contains('9 h · 3') ?? false),
    );
    expect(tooltip, findsOneWidget);
  });
}
