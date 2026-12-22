import 'package:material_ui/material_ui.dart';

ThemeData eduDriveTheme({Brightness brightness = Brightness.light}) {
  final dark = brightness == Brightness.dark;
  return ThemeData(
    useMaterial3: true,
    colorScheme: ColorScheme.fromSeed(
      seedColor: const Color(0xff163b69),
      brightness: brightness,
    ),
    scaffoldBackgroundColor: dark
        ? const Color(0xff101820)
        : const Color(0xfff4f6fa),
    appBarTheme: AppBarTheme(
      centerTitle: false,
      backgroundColor: dark ? const Color(0xff162333) : Colors.white,
      foregroundColor: dark ? Colors.white : const Color(0xff153659),
    ),
    cardTheme: const CardThemeData(
      elevation: 0,
      margin: EdgeInsets.symmetric(vertical: 6),
    ),
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: dark ? const Color(0xff1c2a38) : Colors.white,
      border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(minimumSize: const Size(48, 48)),
    ),
    textButtonTheme: TextButtonThemeData(
      style: TextButton.styleFrom(minimumSize: const Size(48, 48)),
    ),
    dividerTheme: DividerThemeData(
      space: 24,
      color: dark ? const Color(0xff38495a) : const Color(0xffe2e7ef),
    ),
  );
}
