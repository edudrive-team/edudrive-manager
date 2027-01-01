import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/person_rules.dart';
import 'package:flutter_test/flutter_test.dart';

/// Mêmes exemples que PersonNameTests et ContactIdentifierTests côté serveur.
void main() {
  test('noms', () {
    for (final ok in ['Aït-Ben Haddou', "O'Neil", 'محمد', 'عبد الرحمن', 'مُحَمَّد', 'Li', 'a' * 50]) {
      expect(normalizePersonName(ok), ok);
    }
    expect(normalizePersonName('  El   Idrissi '), 'El Idrissi');
    expect(normalizePersonName('O’Neil'), "O'Neil");
    for (final bad in ['', ' ', 'Anas2', '@@', 'A', 'Sara😀', '-Ali', 'Ali-', 'El--Idrissi', 'M. Ali', '٣٤', 'a' * 51]) {
      expect(normalizePersonName(bad), isNull, reason: bad);
    }
  });

  test('emails : tout domaine valide', () {
    for (final ok in ['anas.b@gmail.com', 'x@ensmr.ac.ma', 'a.b+c@ecole.ac.ma', 'sara_1@my-school.outlook.com']) {
      expect(normalizeEmail(ok), ok);
    }
    expect(normalizeEmail(' Sara@Example.TEST '), 'sara@example.test');
    for (final bad in [
      '', 'a@b.c', 'anas@gmail', 'anas@@gmail.com', 'anas @gmail.com', 'anas..b@gmail.com', '.anas@gmail.com', //
      'anas.@gmail.com', 'anas@-gmail.com', 'anas@gmail..com', 'anas@gmail.c0m', '${'a' * 65}@gmail.com',
      '${'a' * 10}@${'${'d' * 60}.' * 4}ma',
    ]) {
      expect(normalizeEmail(bad), isNull, reason: bad);
    }
  });

  test('téléphones marocains, une seule écriture', () {
    for (final ok in ['0612345678', '06 12 34 56 78', '06-12.34 56 78', '+212612345678', '00212 612345678']) {
      expect(normalizeMoroccanPhone(ok), '+212612345678', reason: ok);
    }
    expect(normalizeMoroccanPhone('0522112233'), '+212522112233');
    for (final bad in ['', '061234567', '06123456789', '0812345678', '+21261234567', '+33612345678', '612345678']) {
      expect(normalizeMoroccanPhone(bad), isNull, reason: bad);
    }
  });

  test('contact déjà enregistré avant ces règles : gardé, mais pas remplacé par un autre du même genre', () {
    requireContact(null, '+33612345678', savedPhone: '+33612345678');
    expect(() => requireContact(null, '+33600000000', savedPhone: '+33612345678'),
        throwsA(isA<DomainFailure>().having((e) => e.code, 'code', 'INVALID_PHONE')));
    expect(() => requireContact(' ', null),
        throwsA(isA<DomainFailure>().having((e) => e.code, 'code', 'CONTACT_REQUIRED')));
  });
}
