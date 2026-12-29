import '../../../../core/network/api_transport.dart';

class LearningBook {
  LearningBook(this.mastery, this.weak, this.history, this.labels);
  final double mastery;
  final List<dynamic> weak;
  final List<dynamic> history;
  final Map<int, String> labels;
}

class PedagogyRemote {
  PedagogyRemote(this.api);
  final ApiTransport api;

  Future<LearningBook> book(String studentId) async {
    const base = '/api/v1/pedagogy';
    final results = await Future.wait<dynamic>([
      api.request('GET', '$base/students/$studentId/progress'),
      api.request('GET', '$base/students/$studentId/assessments'),
      api.request('GET', '$base/competencies'),
    ]);
    final progress = results[0] as Map<String, dynamic>;
    return LearningBook(
      (progress['mastery'] as num).toDouble(),
      progress['weakCompetencies'] as List<dynamic>,
      results[1] as List<dynamic>,
      {
        for (final c in results[2] as List<dynamic>)
          c['id'] as int: c['label'] as String,
      },
    );
  }
}
