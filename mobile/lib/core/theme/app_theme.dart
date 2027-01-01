import 'package:material_ui/material_ui.dart';

abstract final class EduColors {
  static const navy = Color(0xff112e50);
  static const turquoise = Color(0xff159b85);
  static const ink = Color(0xff172b4d);
  static const canvas = Color(0xfff4f6fa);
  static const success = Color(0xff0b6f5f);
  static const warning = Color(0xff8a520b);
  static const danger = Color(0xffa3323a);
}

abstract final class EduSpace {
  static const xs = 4.0;
  static const sm = 8.0;
  static const md = 12.0;
  static const lg = 16.0;
  static const page = 20.0;
  static const section = 24.0;
  static const radius = 18.0;
}

ThemeData eduDriveTheme({Brightness brightness = Brightness.light}) {
  final dark = brightness == Brightness.dark;
  final scheme =
      ColorScheme.fromSeed(
        seedColor: EduColors.navy,
        brightness: brightness,
      ).copyWith(
        primary: dark ? const Color(0xffb4cfee) : EduColors.navy,
        onPrimary: dark ? EduColors.navy : Colors.white,
        secondary: dark ? const Color(0xff76d8c1) : EduColors.success,
        secondaryContainer: dark
            ? const Color(0xff18463f)
            : const Color(0xffd9f3eb),
        onSecondaryContainer: dark
            ? const Color(0xffaff5de)
            : const Color(0xff124c41),
        surface: dark ? const Color(0xff172637) : Colors.white,
        onSurface: dark ? const Color(0xffedf3fb) : EduColors.ink,
        outlineVariant: dark
            ? const Color(0xff38495a)
            : const Color(0xffdce4ed),
        error: dark ? const Color(0xffffb3b5) : EduColors.danger,
      );
  final base = ThemeData(useMaterial3: true, colorScheme: scheme);
  final rounded = RoundedRectangleBorder(
    borderRadius: BorderRadius.circular(EduSpace.radius),
  );
  final field = OutlineInputBorder(
    borderRadius: BorderRadius.circular(13),
    borderSide: BorderSide(color: scheme.outlineVariant),
  );
  return base.copyWith(
    scaffoldBackgroundColor: dark ? const Color(0xff101b2a) : EduColors.canvas,
    textTheme: base.textTheme.copyWith(
      headlineMedium: base.textTheme.headlineMedium?.copyWith(
        fontSize: 28,
        fontWeight: FontWeight.w800,
        height: 1.15,
      ),
      headlineSmall: base.textTheme.headlineSmall?.copyWith(
        fontSize: 23,
        fontWeight: FontWeight.w800,
        height: 1.2,
      ),
      titleLarge: base.textTheme.titleLarge?.copyWith(
        fontWeight: FontWeight.w800,
      ),
      titleMedium: base.textTheme.titleMedium?.copyWith(
        fontWeight: FontWeight.w700,
      ),
      bodyMedium: base.textTheme.bodyMedium?.copyWith(height: 1.4),
    ),
    appBarTheme: AppBarTheme(
      centerTitle: false,
      backgroundColor: scheme.surface,
      foregroundColor: scheme.onSurface,
      surfaceTintColor: Colors.transparent,
      elevation: 0,
      titleSpacing: 16,
    ),
    cardTheme: CardThemeData(
      elevation: 0,
      color: scheme.surface,
      margin: const EdgeInsets.symmetric(vertical: 5),
      shape: rounded.copyWith(side: BorderSide(color: scheme.outlineVariant)),
    ),
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: scheme.surface,
      border: field,
      enabledBorder: field,
      focusedBorder: field.copyWith(
        borderSide: BorderSide(color: scheme.primary, width: 1.6),
      ),
      contentPadding: const EdgeInsets.symmetric(horizontal: 14, vertical: 14),
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        minimumSize: const Size(48, 48),
        shape: rounded,
      ),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
        minimumSize: const Size(48, 48),
        shape: rounded,
        side: BorderSide(color: scheme.outlineVariant),
      ),
    ),
    textButtonTheme: TextButtonThemeData(
      style: TextButton.styleFrom(minimumSize: const Size(48, 48)),
    ),
    navigationBarTheme: NavigationBarThemeData(
      backgroundColor: scheme.surface,
      indicatorColor: scheme.secondaryContainer,
      labelTextStyle: WidgetStatePropertyAll(
        base.textTheme.labelSmall?.copyWith(fontWeight: FontWeight.w700),
      ),
    ),
    dividerTheme: DividerThemeData(space: 20, color: scheme.outlineVariant),
  );
}
