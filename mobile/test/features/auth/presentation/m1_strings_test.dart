import 'dart:io';

import 'package:edudrive_mobile/core/localization/app_strings.dart';
import 'package:edudrive_mobile/core/localization/m1_strings.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/documents.dart';
import 'package:edudrive_mobile/features/auth/presentation/widgets/license_category_field.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/auth/domain/usecases/auth_usecases.dart';
import 'package:edudrive_mobile/features/auth/presentation/state/biometric_controller.dart';
import 'package:edudrive_mobile/features/packages/domain/entities/package_entities.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/m1_fakes.dart';

Set<String> placeholders(String text) => {for (final m in RegExp(r'\{(\w+)\}').allMatches(text)) m.group(1)!};

void main() {
  const languages = {'fr': m1StringsFr, 'en': m1StringsEn, 'ar': m1StringsAr};

  test('mêmes clés, préfixées m1., et mêmes paramètres dans les trois langues', () {
    for (final MapEntry(key: lang, value: table) in languages.entries) {
      expect(table.keys.toSet(), m1StringsFr.keys.toSet(), reason: 'clés de $lang');
      for (final MapEntry(:key, :value) in table.entries) {
        expect(key, startsWith('m1.'));
        expect(value.trim(), isNotEmpty, reason: '$lang $key');
        expect(placeholders(value), placeholders(m1StringsFr[key]!), reason: 'paramètres de $lang $key');
      }
    }
  });

  test('les clés de M1 sont servies par AppStrings, celles de M2 restent intactes', () {
    for (final lang in languages.keys) {
      final strings = AppStrings(lang);
      for (final key in m1StringsFr.keys) {
        expect(strings.text(key), languages[lang]![key], reason: '$lang $key');
      }
    }
    expect(const AppStrings('fr').text('appName'), 'EduDrive Manager');
    expect(const AppStrings('en').text('bookings'), isNot(startsWith('m1.')));
  });

  test('chaque clé m1. écrite dans le code existe, familles dynamiques comprises', () {
    final used = <String>{};
    for (final file in Directory('lib').listSync(recursive: true).whereType<File>()) {
      if (!file.path.endsWith('.dart') || file.path.endsWith('m1_strings.dart')) continue;
      used.addAll(RegExp(r"'(m1\.[A-Za-z0-9.]+[A-Za-z0-9])'").allMatches(file.readAsStringSync()).map((m) => m.group(1)!));
    }
    expect(used, isNotEmpty);
    // Clés construites à partir d'une énumération (`'m1.packageStatus.${status.name}'`...).
    used.addAll([
      for (final v in PackageStatus.values) 'm1.packageStatus.${v.name}',
      for (final v in PasswordRule.values) 'm1.password.${v.name}',
      for (final v in PackageAlert.values) ...['m1.alert.student.${v.name}', 'm1.alert.staff.${v.name}'],
      for (final v in LedgerEntryType.values) 'm1.ledger.${v.name}',
      for (final v in StudentStatus.values) 'm1.studentStatus.${v.name}',
      for (final v in AccountStatus.values) 'm1.accountStatus.${v.name}',
      for (final v in ChecklistStatus.values) 'm1.checklist.${v.name}',
      for (final v in DocumentStatus.values) 'm1.checklist.${v.name}',
      for (final v in DocumentType.values) 'm1.documentType.${v.name}',
      for (final v in UserRole.values) 'm1.role.${v.name}',
      for (final v in UnlockFailure.values) 'm1.biometric.failure.${v.name}',
      for (final v in translatedCategories) 'm1.category.$v',
      for (var day = 1; day <= 7; day++) 'm1.day.$day',
    ]);
    expect(used.difference(m1StringsFr.keys.toSet()), isEmpty);
  });

  testWidgets('« Mon forfait » en arabe : textes traduits, unités, lecture de droite à gauche', (tester) async {
    final f = M1Fixture()..packages.mine = package();
    await tester.pumpWidget(f.app('/packages/mine', locale: const Locale('ar')));
    await tester.pumpAndSettle();

    expect(find.text('باقتي'), findsOneWidget);
    expect(find.text('الدقائق المتبقية'), findsOneWidget);
    expect(tester.widget<Text>(find.byKey(const Key('available-minutes'))).data, '1 س 30');
    expect(find.textContaining('رصيد منخفض'), findsOneWidget);
    expect(Directionality.of(tester.element(find.text('باقتي'))), TextDirection.rtl);
  });

  testWidgets('journal d’audit et refus d’accès en anglais', (tester) async {
    final f = M1Fixture(role: UserRole.admin)
      ..audit.records = [auditRecord('a1', 'AUTH', 'LOGIN_SUCCESS', DateTime(2026, 12, 19))];
    await tester.pumpWidget(f.app('/admin/audit', locale: const Locale('en')));
    await tester.pumpAndSettle();
    expect(find.text('Audit log'), findsOneWidget);
    expect(find.text('1 entry'), findsOneWidget);

    final s = M1Fixture(role: UserRole.secretary);
    await tester.pumpWidget(KeyedSubtree(key: UniqueKey(), child: s.app('/admin/audit', locale: const Locale('en'))));
    await tester.pumpAndSettle();
    expect(find.text('This screen is not available for your role.'), findsOneWidget);
  });

  testWidgets('erreur réseau traduite en arabe', (tester) async {
    final f = M1Fixture()..packages.failure = networkDown;
    await tester.pumpWidget(f.app('/packages/mine', locale: const Locale('ar')));
    await tester.pumpAndSettle();
    expect(find.text('تعذّر الاتصال. تحقّق من الشبكة.'), findsOneWidget);
    expect(find.text('إعادة المحاولة'), findsOneWidget);
  });
}
