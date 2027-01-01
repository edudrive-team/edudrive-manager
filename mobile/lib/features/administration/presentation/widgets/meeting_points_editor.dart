import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../../auth/presentation/widgets/auth_form.dart';
import '../../domain/entities/school.dart';
import 'account_fields.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';

/// Coordonnées collées depuis une carte (« 33.58990, -7.59120 »), ou null si elles sont invalides.
(double, double)? parseCoordinates(String text) {
  final match = RegExp(r'^\s*(-?\d+(?:\.\d+)?)\s*[,;\s]\s*(-?\d+(?:\.\d+)?)\s*$').firstMatch(text);
  if (match == null) return null;
  final latitude = double.parse(match[1]!), longitude = double.parse(match[2]!);
  return latitude.abs() <= 90 && longitude.abs() <= 180 ? (latitude, longitude) : null;
}

/// Lieux de rendez-vous de l'école ; enregistrés avec le reste de la configuration.
class MeetingPointsEditor extends StatelessWidget {
  const MeetingPointsEditor({super.key, required this.points, required this.onChanged});
  final List<MeetingPoint> points;
  final ValueChanged<List<MeetingPoint>>? onChanged;

  static const _max = 20;

  Future<void> _edit(BuildContext context, [MeetingPoint? point]) async {
    final edited = await showDialog<MeetingPoint>(
      context: context,
      builder: (_) => _PointDialog(
        point: point,
        otherNames: {
          for (final p in points)
            if (p != point) p.name.toLowerCase(),
        },
      ),
    );
    if (edited == null) return;
    onChanged!(point == null ? [...points, edited] : [for (final p in points) p == point ? edited : p]);
  }

  @override
  Widget build(BuildContext context) => Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          if (points.isEmpty) Text(context.t('m1.meeting.none')),
          for (final p in points)
            ListTile(
              contentPadding: EdgeInsets.zero,
              leading: const Icon(Icons.place_outlined),
              title: Text(p.name),
              subtitle: Text([?p.address, '${p.latitude}, ${p.longitude}'].join('\n')),
              onTap: onChanged == null ? null : () => _edit(context, p),
              trailing: IconButton(
                tooltip: context.t('m1.meeting.remove', {'name': p.name}),
                icon: const Icon(Icons.delete_outline),
                onPressed: onChanged == null ? null : () => onChanged!([...points]..remove(p)),
              ),
            ),
          Align(
            alignment: AlignmentDirectional.centerStart,
            child: TextButton.icon(
              onPressed: onChanged == null || points.length >= _max ? null : () => _edit(context),
              icon: const Icon(Icons.add_location_alt_outlined),
              label: Text(context.t('m1.meeting.add')),
            ),
          ),
        ],
      );
}

class _PointDialog extends StatefulWidget {
  const _PointDialog({this.point, required this.otherNames});
  final MeetingPoint? point;
  final Set<String> otherNames;

  @override
  State<_PointDialog> createState() => _PointDialogState();
}

class _PointDialogState extends State<_PointDialog> {
  final form = GlobalKey<FormState>();
  late final name = TextEditingController(text: widget.point?.name),
      address = TextEditingController(text: widget.point?.address),
      gps = TextEditingController(
        text: widget.point == null ? '' : '${widget.point!.latitude}, ${widget.point!.longitude}',
      );

  @override
  void dispose() {
    for (final c in [name, address, gps]) {
      c.dispose();
    }
    super.dispose();
  }

  void _done() {
    if (!form.currentState!.validate()) return;
    final (latitude, longitude) = parseCoordinates(gps.text)!;
    Navigator.pop(
      context,
      MeetingPoint(
        id: widget.point?.id,
        name: name.text.trim(),
        address: textOrNull(address),
        latitude: latitude,
        longitude: longitude,
      ),
    );
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
        scrollable: true,
        title: Text(context.t(widget.point == null ? 'm1.meeting.add' : 'm1.meeting.edit')),
        content: Form(
          key: form,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextFormField(
                controller: name,
                maxLength: 100,
                decoration: InputDecoration(label: FittedLabel(context.t('m1.meeting.name'))),
                validator: (v) =>
                    requiredField(context)(v) ??
                    (widget.otherNames.contains(v!.trim().toLowerCase()) ? context.t('m1.meeting.duplicate') : null),
              ),
              TextFormField(
                controller: address,
                maxLength: 255,
                decoration: InputDecoration(label: FittedLabel(context.t('m1.settings.address'))),
              ),
              TextFormField(
                controller: gps,
                textDirection: TextDirection.ltr,
                decoration: InputDecoration(
                  label: FittedLabel(context.t('m1.meeting.gps')),
                  helperText: context.t('m1.meeting.gpsHint'),
                  helperMaxLines: 6,
                ),
                validator: (v) => parseCoordinates(v ?? '') == null ? context.t('m1.meeting.gpsInvalid') : null,
              ),
            ],
          ),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: Text(context.t('m1.cancel'))),
          FilledButton(key: const Key('meeting-ok'), onPressed: _done, child: Text(context.t('m1.meeting.ok'))),
        ],
      );
}
