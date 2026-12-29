import 'package:material_ui/material_ui.dart';
import 'package:speech_to_text/speech_to_text.dart';

class CommentTools extends StatefulWidget {
  const CommentTools({super.key, required this.controller});

  final TextEditingController controller;

  @override
  State<CommentTools> createState() => _CommentToolsState();
}

class _CommentToolsState extends State<CommentTools> {
  final speech = SpeechToText();

  Future<void> dictate() async {
    if (!await speech.initialize() || !mounted) return;

    final before = widget.controller.text;

    await speech.listen(
      onResult: (r) {
        widget.controller.text =
            '$before ${r.recognizedWords}'.trim();
      },
    );
  }

  @override
  void dispose() {
    speech.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Wrap(
    spacing: 8,
    children: [
      for (final text in const [
        'Bonne maîtrise.',
        'Contrôles visuels à renforcer.',
        'Freinage à travailler.',
      ])
        ActionChip(
          label: Text(text),
          onPressed: () {
            widget.controller.text =
                '${widget.controller.text} $text'.trim();
          },
        ),
      IconButton(
        onPressed: dictate,
        icon: const Icon(Icons.mic),
      ),
    ],
  );
}