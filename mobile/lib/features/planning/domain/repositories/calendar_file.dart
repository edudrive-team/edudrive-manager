import 'dart:typed_data';

abstract interface class CalendarFiles {
  Future<String> save(Uint8List bytes);
  Future<void> share(String handle);
  Future<bool> open(String handle);
}
