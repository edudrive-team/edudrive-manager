import 'dart:io';

import 'package:open_filex/open_filex.dart';
import 'package:path_provider/path_provider.dart';

import '../../../core/network/api_transport.dart';

Future<void> openPdf(ApiTransport api, String path, String name) async {
  final bytes = await api.download(path);
  final folder = await getTemporaryDirectory();
  final file = File('${folder.path}/$name');

  await file.writeAsBytes(bytes);

  await OpenFilex.open(file.path);
}