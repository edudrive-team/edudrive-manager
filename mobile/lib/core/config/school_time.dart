import 'package:intl/intl.dart';
import 'package:timezone/data/latest.dart' as data;
import 'package:timezone/timezone.dart' as tz;

class SchoolTime {
  SchoolTime([String zone = 'Africa/Casablanca']) {
    data.initializeTimeZones();
    location = tz.getLocation(zone);
  }
  late final tz.Location location;
  tz.TZDateTime local(DateTime instant) =>
      tz.TZDateTime.from(instant.toUtc(), location);
  DateTime dayStart(DateTime date) =>
      tz.TZDateTime(location, date.year, date.month, date.day).toUtc();
  DateTime atTime(DateTime date, int hour, int minute) => tz.TZDateTime(
    location,
    date.year,
    date.month,
    date.day,
    hour,
    minute,
  ).toUtc();

  /// Un jour civil peut durer 23 ou 25 heures : ne pas ajouter 24 h pour changer de date.
  DateTime addDays(DateTime instant, int days) {
    final civil = local(instant);
    return tz.TZDateTime(
      location,
      civil.year,
      civil.month,
      civil.day + days,
    ).toUtc();
  }

  String date(DateTime instant, String locale) =>
      DateFormat.yMMMd(locale).format(local(instant));
  String clock(DateTime instant, String locale) =>
      DateFormat.Hm(locale).format(local(instant));
  String dayQuery(DateTime date) => DateFormat('yyyy-MM-dd').format(date);
}
