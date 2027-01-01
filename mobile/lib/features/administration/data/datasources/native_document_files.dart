import 'dart:io';

import 'package:image_picker/image_picker.dart';
import 'package:open_filex/open_filex.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

import '../../domain/entities/documents.dart';
import '../../domain/repositories/document_files.dart';

/// Photo d'une pièce (appareil photo ou galerie), compressée pour rester sous 5 Mo.
class NativeDocumentPicker implements DocumentPicker {
  NativeDocumentPicker([ImagePicker? picker]) : _picker = picker ?? ImagePicker();
  final ImagePicker _picker;

  @override
  Future<LocalFile?> pick(PickSource source, {bool portrait = false}) async {
    final side = portrait ? 1024.0 : 2400.0;
    final file = await _picker.pickImage(
      source: source == PickSource.camera ? ImageSource.camera : ImageSource.gallery,
      maxWidth: side,
      maxHeight: side,
      imageQuality: 85,
    );
    if (file == null) return null;
    final name = file.name.isEmpty ? 'piece.jpg' : file.name;
    return LocalFile(name: name, contentType: file.mimeType ?? _typeOf(name), bytes: await file.readAsBytes());
  }

  static String _typeOf(String name) {
    final lower = name.toLowerCase();
    if (lower.endsWith('.png')) return 'image/png';
    if (lower.endsWith('.pdf')) return 'application/pdf';
    if (lower.endsWith('.jpg') || lower.endsWith('.jpeg')) return 'image/jpeg';
    // Type inconnu : le domaine refusera avec un message clair (HEIC...).
    return 'application/octet-stream';
  }
}

class NativeDocumentFiles implements DocumentFiles {
  @override
  Future<String> save(DownloadedFile file) async {
    // Stockage temporaire privé : les pièces d'identité ne vont pas dans un dossier partagé.
    final directory = await getTemporaryDirectory();
    final safeName = file.fileName.replaceAll(RegExp(r'[^\w.\-]'), '_');
    final target = File('${directory.path}/edudrive-${DateTime.now().microsecondsSinceEpoch}-$safeName');
    await target.writeAsBytes(file.bytes, flush: true);
    return target.path;
  }

  @override
  Future<bool> open(String handle, String contentType) async =>
      (await OpenFilex.open(handle, type: contentType)).type == ResultType.done;

  @override
  Future<void> share(String handle, DownloadedFile file) async {
    await SharePlus.instance.share(
      ShareParams(files: [XFile(handle, mimeType: file.contentType)], fileNameOverrides: [file.fileName]),
    );
  }
}
