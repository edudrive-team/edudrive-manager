
import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/config/m2_dependencies.dart';

class PracticalResultPage extends StatefulWidget {
  const PracticalResultPage({super.key});

  @override
  State<PracticalResultPage> createState() => _PracticalResultPageState();
}

class _PracticalResultPageState extends State<PracticalResultPage> {
  final observations = TextEditingController();

  List<Map<String, dynamic>> students = [];
  String? selectedStudentId;

  DateTime takenOn = DateTime.now();
  bool passed = false;
  bool eliminatoryFault = false;
  bool busy = false;
  bool loadingStudents = true;

  String? error;

  @override
  void initState() {
    super.initState();

    WidgetsBinding.instance.addPostFrameCallback((_) {
      loadStudents();
    });
  }

  Future<void> loadStudents() async {
    if (!mounted) return;

    setState(() {
      loadingStudents = true;
      error = null;
    });

    try {
      final response = await M2Scope.of(context).api.request(
        'GET',
        '/api/v1/admin/students',
        query: {
          'page': '0',
          'size': '100',
        },
      );

      if (response is! Map) {
        throw Exception('Format de réponse invalide.');
      }

      final rawItems = response['items'];

      if (rawItems is! List) {
        throw Exception('La liste des élèves est introuvable.');
      }

      final loadedStudents = rawItems
          .whereType<Map>()
          .map((item) => Map<String, dynamic>.from(item))
          .where((student) => student['accountStatus'] == 'ACTIVE')
          .toList();

      if (!mounted) return;

      setState(() {
        students = loadedStudents;
        loadingStudents = false;
      });
    } catch (e) {
      if (!mounted) return;

      setState(() {
        loadingStudents = false;
        error = 'Impossible de charger les élèves : $e';
      });
    }
  }

  Future<void> chooseDate() async {
    final selected = await showDatePicker(
      context: context,
      initialDate: takenOn,
      firstDate: DateTime(2020),
      lastDate: DateTime.now(),
    );

    if (selected != null) {
      setState(() => takenOn = selected);
    }
  }

  Future<void> save() async {
    final id = selectedStudentId;

    if (id == null) {
      setState(() => error = 'Veuillez sélectionner un élève.');
      return;
    }

    setState(() {
      busy = true;
      error = null;
    });

    try {
      final date =
          '${takenOn.year.toString().padLeft(4, '0')}-'
          '${takenOn.month.toString().padLeft(2, '0')}-'
          '${takenOn.day.toString().padLeft(2, '0')}';

      await M2Scope.of(context).api.request(
        'POST',
        '/api/v1/exams/driving/practical',
        body: {
          'studentId': id,
          'takenOn': date,
          'passed': passed,
          'eliminatoryFault': eliminatoryFault,
          'observations': observations.text.trim().isEmpty
              ? null
              : observations.text.trim(),
        },
      );

      if (!mounted) return;

      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('Résultat pratique enregistré.'),
        ),
      );

      observations.clear();

      setState(() {
        selectedStudentId = null;
        passed = false;
        eliminatoryFault = false;
      });
    } catch (e) {
      if (mounted) {
        setState(() => error = e.toString());
      }
    } finally {
      if (mounted) {
        setState(() => busy = false);
      }
    }
  }

  @override
  void dispose() {
    observations.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final isBackOffice =
        M1Scope.maybeOf(context)?.role.isBackOffice == true;

    if (!isBackOffice) {
      return const Scaffold(
        body: Center(
          child: Text('Accès non autorisé.'),
        ),
      );
    }

    return Scaffold(
      appBar: AppBar(
        title: const Text('Résultats des examens pratiques'),
      ),
      body: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 650),
          child: ListView(
            padding: const EdgeInsets.all(20),
            children: [
              const Text(
                'Enregistrer un résultat d’examen pratique',
                style: TextStyle(
                  fontSize: 20,
                  fontWeight: FontWeight.bold,
                ),
              ),
              const SizedBox(height: 20),

              // Sélection de l'élève
              if (loadingStudents)
                const Center(
                  child: CircularProgressIndicator(),
                )
              else if (students.isEmpty)
                Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    const Text(
                      'Aucun élève actif disponible.',
                    ),
                    TextButton.icon(
                      onPressed: loadStudents,
                      icon: const Icon(Icons.refresh),
                      label: const Text('Réessayer'),
                    ),
                  ],
                )
              else
                DropdownButtonFormField<String>(
                  initialValue: selectedStudentId,
                  isExpanded: true,
                  decoration: const InputDecoration(
                    labelText: 'Sélectionner un élève',
                    border: OutlineInputBorder(),
                  ),
                  items: students.map((student) {
                    final id = student['id'].toString();
                    final firstName = student['firstName'] ?? '';
                    final lastName = student['lastName'] ?? '';

                    return DropdownMenuItem<String>(
                      value: id,
                      child: Text('$lastName $firstName'),
                    );
                  }).toList(),
                  onChanged: busy
                      ? null
                      : (value) {
                          setState(() {
                            selectedStudentId = value;
                            error = null;
                          });
                        },
                ),

              if (!loadingStudents && students.isNotEmpty)
                Align(
                  alignment: Alignment.centerLeft,
                  child: TextButton.icon(
                    onPressed: loadStudents,
                    icon: const Icon(Icons.refresh),
                    label: const Text('Actualiser les élèves'),
                  ),
                ),

              const SizedBox(height: 12),

              // Date de l'examen
              ListTile(
                contentPadding: EdgeInsets.zero,
                title: const Text('Date de l’examen'),
                subtitle: Text(
                  '${takenOn.day.toString().padLeft(2, '0')}/'
                  '${takenOn.month.toString().padLeft(2, '0')}/'
                  '${takenOn.year}',
                ),
                trailing: const Icon(Icons.calendar_month),
                onTap: busy ? null : chooseDate,
              ),

              const Divider(),

              // Résultat
              SwitchListTile(
                contentPadding: EdgeInsets.zero,
                title: const Text('Examen réussi'),
                value: passed,
                onChanged: busy
                    ? null
                    : (value) => setState(() => passed = value),
              ),

              SwitchListTile(
                contentPadding: EdgeInsets.zero,
                title: const Text('Faute éliminatoire'),
                subtitle: const Text(
                  'Une faute éliminatoire entraîne automatiquement un échec.',
                ),
                value: eliminatoryFault,
                onChanged: busy
                    ? null
                    : (value) =>
                        setState(() => eliminatoryFault = value),
              ),

              const SizedBox(height: 12),

              // Observations
              TextField(
                controller: observations,
                enabled: !busy,
                maxLines: 4,
                maxLength: 2000,
                decoration: const InputDecoration(
                  labelText: 'Observations',
                  border: OutlineInputBorder(),
                  alignLabelWithHint: true,
                ),
              ),

              if (error != null) ...[
                const SizedBox(height: 12),
                Text(
                  error!,
                  style: TextStyle(
                    color: Theme.of(context).colorScheme.error,
                  ),
                ),
              ],

              const SizedBox(height: 16),

              // Enregistrement
              FilledButton.icon(
                onPressed: busy || loadingStudents || students.isEmpty
                    ? null
                    : save,
                icon: busy
                    ? const SizedBox(
                        width: 18,
                        height: 18,
                        child: CircularProgressIndicator(
                          strokeWidth: 2,
                        ),
                      )
                    : const Icon(Icons.save),
                label: const Text('Enregistrer le résultat'),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
