import 'dart:io';
import 'dart:typed_data';

import 'package:open_filex/open_filex.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

import '../../domain/repositories/calendar_file.dart';

class NativeCalendarFiles implements CalendarFiles {
  @override
  Future<String> save(Uint8List bytes) async {
    final directory = await getTemporaryDirectory();
    final file = File(
      '${directory.path}/edudrive-${DateTime.now().microsecondsSinceEpoch}.ics',
    );
    await file.writeAsBytes(bytes, flush: true);
    return file.path;
  }

  @override
  Future<void> share(String handle) async {
    await SharePlus.instance.share(
      ShareParams(
        files: [XFile(handle, mimeType: 'text/calendar')],
        fileNameOverrides: ['edudrive-planning.ics'],
      ),
    );
  }

  @override
  Future<bool> open(String handle) async =>
      (await OpenFilex.open(handle, type: 'text/calendar')).type ==
      ResultType.done;
}
