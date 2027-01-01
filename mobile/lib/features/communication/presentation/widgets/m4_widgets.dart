import 'package:material_ui/material_ui.dart';

import '../../../../core/network/m4_api.dart';
import '../../../../core/widgets/async_panel.dart';

typedef Json = Map<String, dynamic>;
typedef M4Command = Future<dynamic> Function(Json values, String key);

/// Choisit le libellé selon la langue active de l'application.
String m4t(BuildContext context, String key) {
  const labels = <String, List<String>>{
    'dashboard': ['Tableau de bord', 'لوحة القيادة', 'Dashboard'],
    'fleet': ['Flotte', 'الأسطول', 'Fleet'],
    'notifications': ['Notifications', 'الإشعارات', 'Notifications'],
    'communication': ['Communication', 'التواصل', 'Communication'],
    'workspace': ['Espace de gestion', 'فضاء الإدارة', 'Management workspace'],
    'refresh': ['Actualiser', 'تحديث', 'Refresh'],
    'save': ['Enregistrer', 'حفظ', 'Save'],
    'cancel': ['Annuler', 'إلغاء', 'Cancel'],
    'empty': ['Aucun résultat', 'لا توجد نتائج', 'No results'],
    'add': ['Ajouter un véhicule', 'إضافة مركبة', 'Add vehicle'],
    'registration': ['Immatriculation', 'رقم التسجيل', 'Registration'],
    'make': ['Marque', 'العلامة', 'Make'],
    'model': ['Modèle', 'الطراز', 'Model'],
    'year': ['Année', 'السنة', 'Year'],
    'licenseCategory': [
      'Catégorie de permis',
      'صنف الرخصة',
      'License category',
    ],
    'gearbox': ['Boîte de vitesses', 'ناقل الحركة', 'Gearbox'],
    'fuelType': ['Carburant', 'الوقود', 'Fuel type'],
    'tankCapacityLiters': [
      'Capacité du réservoir (L)',
      'سعة الخزان',
      'Tank capacity (L)',
    ],
    'odometerKm': ['Kilométrage', 'عداد المسافة', 'Odometer'],
    'maintenanceIntervalKm': [
      'Intervalle entretien (km)',
      'فاصل الصيانة',
      'Service interval (km)',
    ],
    'insuranceValidFrom': [
      'Début assurance',
      'بداية التأمين',
      'Insurance start',
    ],
    'insuranceValidUntil': ['Fin assurance', 'نهاية التأمين', 'Insurance end'],
    'inspectionValidUntil': [
      'Fin contrôle',
      'نهاية الفحص',
      'Inspection expiry',
    ],
    'reading': ['Relevé', 'قراءة', 'Reading'],
    'fuelLiters': ['Carburant (L)', 'الوقود (لتر)', 'Fuel (L)'],
    'incident': ['Signaler un incident', 'الإبلاغ عن حادث', 'Report incident'],
    'description': ['Description', 'الوصف', 'Description'],
    'maintenance': [
      'Planifier un entretien',
      'تخطيط الصيانة',
      'Schedule maintenance',
    ],
    'dueDate': [
      'Échéance (AAAA-MM-JJ)',
      'تاريخ الاستحقاق',
      'Due date (YYYY-MM-DD)',
    ],
    'dueOdometerKm': ['Échéance (km)', 'المسافة المستحقة', 'Due odometer'],
    'history': ['Historique', 'السجل', 'History'],
    'incidents': ['Incidents', 'الحوادث', 'Incidents'],
    'resolve': ['Résoudre', 'حل', 'Resolve'],
    'preferences': ['Préférences', 'التفضيلات', 'Preferences'],
    'channel': ['Canal', 'القناة', 'Channel'],
    'enabled': ['Activé (true/false)', 'مفعل', 'Enabled (true/false)'],
    'read': ['Marquer comme lu', 'تحديد كمقروء', 'Mark as read'],
    'from': ['Du', 'من', 'From'],
    'to': ['Au', 'إلى', 'To'],
    'export': ['Exporter', 'تصدير', 'Export'],
    'message': ['Envoyer un message', 'إرسال رسالة', 'Send message'],
    'contextType': [
      'Contexte (LESSON/DOSSIER)',
      'السياق',
      'Context (LESSON/DOSSIER)',
    ],
    'contextId': ['Identifiant du contexte', 'معرف السياق', 'Context ID'],
    'recipientId': ['Destinataire', 'المستلم', 'Recipient ID'],
    'body': ['Message', 'الرسالة', 'Message'],
    'feedback': ['Évaluation', 'تقييم', 'Feedback'],
    'targetId': ['Utilisateur évalué', 'المستخدم المقيم', 'Target user ID'],
    'rating': ['Note (1–5)', 'الدرجة', 'Rating (1–5)'],
    'comment': ['Commentaire', 'تعليق', 'Comment'],
    'alert': ['Créer une alerte', 'إنشاء تنبيه', 'Create alert'],
    'alertType': [
      'Type (EMERGENCY/APPROACH/FLEET/REPORT)',
      'نوع التنبيه',
      'Alert type',
    ],
    'details': [
      'Détails et position si nécessaire',
      'التفاصيل والموقع',
      'Details and position if needed',
    ],
    'weather': ['Météo', 'الطقس', 'Weather'],
    'emergencyLocation': ['Urgence avec ma position', 'طوارئ مع موقعي', 'Emergency with my location'],
    'locationUnavailable': [
      'Position indisponible. Tu peux saisir les coordonnées dans le formulaire d’alerte.',
      'الموقع غير متاح. يمكنك إدخال الإحداثيات في نموذج التنبيه.',
      'Location unavailable. You can enter coordinates in the alert form.',
    ],
    'area': ['Ville', 'المدينة', 'City'],
    'insurance': ['Ajouter une assurance', 'إضافة تأمين', 'Add insurance'],
    'inspection': ['Ajouter un contrôle', 'إضافة فحص', 'Add inspection'],
    'repair': ['Ouvrir une réparation', 'فتح إصلاح', 'Open repair'],
    'maintenanceHistory': [
      'Historique entretiens',
      'سجل الصيانة',
      'Maintenance history',
    ],
    'insuranceHistory': [
      'Historique assurances',
      'سجل التأمين',
      'Insurance history',
    ],
    'inspectionHistory': [
      'Historique contrôles',
      'سجل الفحص',
      'Inspection history',
    ],
    'repairHistory': [
      'Historique réparations',
      'سجل الإصلاح',
      'Repair history',
    ],
    'insurer': ['Assureur', 'شركة التأمين', 'Insurer'],
    'policyNumber': ['Numéro de police', 'رقم الوثيقة', 'Policy number'],
    'validFrom': ['Début (AAAA-MM-JJ)', 'تاريخ البداية', 'Start (YYYY-MM-DD)'],
    'validUntil': ['Fin (AAAA-MM-JJ)', 'تاريخ النهاية', 'End (YYYY-MM-DD)'],
    'inspectedAt': ['Date du contrôle', 'تاريخ الفحص', 'Inspection date'],
    'result': ['Résultat', 'النتيجة', 'Result'],
    'incidentId': ['Identifiant incident', 'معرف الحادث', 'Incident ID'],
    'latitude': ['Latitude', 'خط العرض', 'Latitude'],
    'longitude': ['Longitude', 'خط الطول', 'Longitude'],
    'photo': ['Ajouter une photo', 'إضافة صورة', 'Add photo'],
    'typePreferences': [
      'Préférences par type',
      'التفضيلات حسب النوع',
      'Preferences by type',
    ],
    'eventType': [
      'Type (MESSAGE, WEATHER, LESSON_REMINDER...)',
      'نوع الإشعار',
      'Event type',
    ],
    'severity': ['Gravité', 'الخطورة', 'Severity'],
    'status': ['Statut', 'الحالة', 'Status'],
    'complete': ['Terminer', 'إنهاء', 'Complete'],
  };
  final language = Localizations.localeOf(context).languageCode;
  final index = language == 'ar'
      ? 1
      : language == 'en'
      ? 2
      : 0;
  return labels[key]?[index] ?? key;
}

/// Décrit un champ de formulaire, son type et ses éventuelles valeurs proposées.
class M4Field {
  const M4Field(
    this.key, {
    this.number = false,
    this.optional = false,
    this.options = const [],
    this.initial = '',
  });
  final String key, initial;
  final bool number, optional;
  final List<String> options;
}

/// Crée une clé pour la commande et renvoie le résultat du formulaire.
Future<bool> m4Form(
  BuildContext context,
  String title,
  List<M4Field> fields,
  M4Command command,
) async {
  final key = M4Api.commandKey();
  return await showDialog<bool>(
        context: context,
        builder: (_) => _M4Form(
          title: title,
          fields: fields,
          command: command,
          commandKey: key,
        ),
      ) ??
      false;
}

/// Décrit le formulaire partagé et l'opération appelée à sa validation.
class _M4Form extends StatefulWidget {
  const _M4Form({
    required this.title,
    required this.fields,
    required this.command,
    required this.commandKey,
  });
  final String title, commandKey;
  final List<M4Field> fields;
  final M4Command command;
  @override
  State<_M4Form> createState() => _M4FormState();
}

/// Conserve les saisies pendant l'envoi et affiche les erreurs éventuelles.
class _M4FormState extends State<_M4Form> {
  final form = GlobalKey<FormState>();
  late final values = {
    for (final f in widget.fields)
      f.key: f.initial.isNotEmpty
          ? f.initial
          : f.options.isNotEmpty
          ? f.options.first
          : '',
  };
  bool busy = false;
  Object? error;
  /// Valide les champs puis exécute la commande avec sa clé de suivi.
  Future<void> submit() async {
    if (!(form.currentState?.validate() ?? false)) return;
    setState(() {
      busy = true;
      error = null;
    });
    try {
      // Seuls les champs renseignés sont envoyés à l'API.
      final body = <String, dynamic>{};
      for (final f in widget.fields) {
        final v = values[f.key]!.trim();
        if (v.isNotEmpty) body[f.key] = f.number ? num.parse(v) : v;
      }
      await widget.command(body, widget.commandKey);
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) {
        setState(() {
          error = e;
          busy = false;
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) => PopScope(
    canPop: !busy,
    child: AlertDialog(
      title: Text(m4t(context, widget.title)),
      content: SizedBox(
        width: 440,
        child: SingleChildScrollView(
          child: Form(
            key: form,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                for (final f in widget.fields)
                  Padding(
                    padding: const EdgeInsets.symmetric(vertical: 6),
                    child: f.options.isNotEmpty
                        ? DropdownButtonFormField<String>(
                            initialValue: values[f.key],
                            decoration: InputDecoration(
                              labelText: m4t(context, f.key),
                            ),
                            items: [
                              for (final o in f.options)
                                DropdownMenuItem(value: o, child: Text(o)),
                            ],
                            onChanged: busy
                                ? null
                                : (v) => values[f.key] = v ?? '',
                          )
                        : TextFormField(
                            initialValue: values[f.key],
                            enabled: !busy,
                            keyboardType: f.number
                                ? const TextInputType.numberWithOptions(
                                    decimal: true,
                                  )
                                : TextInputType.text,
                            decoration: InputDecoration(
                              labelText: m4t(context, f.key),
                            ),
                            onChanged: (v) => values[f.key] = v,
                            validator: (v) {
                              if (v == null || v.trim().isEmpty) {
                                return f.optional ? null : m4t(context, 'save');
                              }
                              if (f.number && num.tryParse(v) == null) {
                                return 'Invalid';
                              }
                              return null;
                            },
                          ),
                  ),
                if (error != null)
                  Text(
                    error.toString(),
                    style: TextStyle(
                      color: Theme.of(context).colorScheme.error,
                    ),
                  ),
                if (busy) const LinearProgressIndicator(),
              ],
            ),
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: busy ? null : () => Navigator.pop(context),
          child: Text(m4t(context, 'cancel')),
        ),
        FilledButton(
          onPressed: busy ? null : submit,
          child: Text(m4t(context, 'save')),
        ),
      ],
    ),
  );
}

/// Charge une liste distante et affiche ses états de chargement, d'erreur et de résultat vide.
class M4List extends StatelessWidget {
  const M4List({
    super.key,
    required this.load,
    required this.revision,
    required this.row,
  });
  final Future<dynamic> Function() load;
  final int revision;
  final Widget Function(Json) row;
  @override
  Widget build(BuildContext context) => AsyncPanel<dynamic>(
    load: load,
    revision: revision,
    builder: (data) {
      if (data is! List || data.isEmpty) {
        return Center(child: Text(m4t(context, 'empty')));
      }
      return ListView(
        children: [
          for (final item in data)
            if (item is Map) row(Map<String, dynamic>.from(item)),
        ],
      );
    },
  );
}

/// Regroupe les écrans M4 dans des onglets.
class M4Workspace extends StatelessWidget {
  const M4Workspace({super.key, required this.pages, required this.labels});
  final List<Widget> pages;
  final List<String> labels;
  @override
  Widget build(BuildContext context) => DefaultTabController(
    length: pages.length,
    child: Scaffold(
      appBar: AppBar(
        title: Text(m4t(context, 'workspace')),
        bottom: TabBar(
          isScrollable: true,
          tabs: [for (final l in labels) Tab(text: m4t(context, l))],
        ),
      ),
      body: TabBarView(children: pages),
    ),
  );
}
