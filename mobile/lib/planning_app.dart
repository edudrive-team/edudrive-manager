import 'package:material_ui/material_ui.dart';

import 'core/config/m1_dependencies.dart';
import 'core/config/m2_dependencies.dart';
import 'core/config/session_bridge.dart';
import 'core/localization/app_strings.dart';
import 'core/routing/m1_routes.dart';
import 'core/routing/planning_routes.dart';
import 'core/theme/app_theme.dart';
import 'core/workspace/role_shell.dart';

typedef PlanningComposition = M2Dependencies Function(MemberSession session);

/// Point de raccordement du socle commun : M1 garde la propriété de la connexion et du jeton.
class EduDrivePlanningApp extends StatefulWidget {
  const EduDrivePlanningApp({
    super.key,
    required this.sessions,
    required this.compose,
    this.onSignIn,
    this.signIn,
    this.composeM1,
    this.onSignOut,
    this.initialLocale,
  });
  final SessionBridge sessions;
  final PlanningComposition compose;
  final VoidCallback? onSignIn;

  /// Écran de connexion de M1, affiché sans session ; reçoit le menu des langues.
  final Widget Function(BuildContext context, Widget languageMenu)? signIn;

  /// Dépendances des écrans de M1, recomposées à chaque nouvelle session.
  final M1Dependencies Function()? composeM1;
  final Future<void> Function()? onSignOut;
  final Locale? initialLocale;
  @override
  State<EduDrivePlanningApp> createState() => _EduDrivePlanningAppState();
}

class _EduDrivePlanningAppState extends State<EduDrivePlanningApp>
    with WidgetsBindingObserver {
  M2Dependencies? dependencies;
  M1Dependencies? m1;
  late Locale locale;
  GlobalKey<NavigatorState> navigator = GlobalKey();
  @override
  void initState() {
    super.initState();
    locale = widget.initialLocale ?? const Locale('fr');
    widget.sessions.addListener(sessionChanged);
    WidgetsBinding.instance.addObserver(this);
    compose();
  }

  void compose() {
    final session = widget.sessions.session;
    dependencies = session == null ? null : widget.compose(session);
    m1 = session == null ? null : widget.composeM1?.call();
    dependencies?.realtime.start();
  }

  void sessionChanged() {
    dependencies?.dispose();
    compose();
    setState(() => navigator = GlobalKey());
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      dependencies?.realtime.start();
    } else if (state == AppLifecycleState.paused ||
        state == AppLifecycleState.detached) {
      dependencies?.realtime.stop();
    }
  }

  @override
  void dispose() {
    widget.sessions.removeListener(sessionChanged);
    WidgetsBinding.instance.removeObserver(this);
    dependencies?.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => MaterialApp(
    navigatorKey: navigator,
    title: 'EduDrive Manager',
    debugShowCheckedModeBanner: false,
    theme: eduDriveTheme(),
    darkTheme: eduDriveTheme(brightness: Brightness.dark),
    locale: locale,
    supportedLocales: AppStrings.supported,
    localizationsDelegates: const [
      AppStrings.delegate,
      ...GlobalMaterialLocalizations.delegates,
    ],
    builder: (context, child) {
      final d = dependencies;
      if (d == null) return child!;
      final m1 = this.m1;
      final content = M2Scope(
        dependencies: d,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (d.testLabel)
              Material(
                color: Colors.amber,
                child: SafeArea(
                  bottom: false,
                  child: Padding(
                    padding: const EdgeInsets.all(8),
                    child: Text(
                      context.t('testData'),
                      textDirection: Directionality.of(context),
                    ),
                  ),
                ),
              ),
            Expanded(
              child: MediaQuery.removePadding(
                context: context,
                removeTop: d.testLabel,
                child: child!,
              ),
            ),
          ],
        ),
      );
      return m1 == null ? content : M1Scope(dependencies: m1, child: content);
    },
    onGenerateRoute: (settings) =>
        m1Route(settings, m1) ?? planningRoute(settings, dependencies),
    home: dependencies == null
        ? widget.signIn == null
              ? _Landing(
                  onSignIn: widget.onSignIn,
                  onLocale: (v) => setState(() => locale = v),
                  locale: locale,
                )
              : Builder(
                  builder: (context) => widget.signIn!(
                    context,
                    _LanguageMenu(
                      locale: locale,
                      onChanged: (v) => setState(() => locale = v),
                    ),
                  ),
                )
        : RoleShell(
            onSignOut: widget.onSignOut,
            languageMenu: _LanguageMenu(
              locale: locale,
              onChanged: (v) => setState(() => locale = v),
            ),
          ),
  );
}

class _LanguageMenu extends StatelessWidget {
  const _LanguageMenu({required this.locale, required this.onChanged});
  final Locale locale;
  final ValueChanged<Locale> onChanged;
  @override
  Widget build(BuildContext context) => PopupMenuButton<Locale>(
    tooltip: context.t('language'),
    icon: const Icon(Icons.language),
    onSelected: onChanged,
    itemBuilder: (context) => const [
      PopupMenuItem(value: Locale('fr'), child: Text('Français')),
      PopupMenuItem(value: Locale('ar'), child: Text('العربية')),
      PopupMenuItem(value: Locale('en'), child: Text('English')),
    ],
  );
}

class _Landing extends StatelessWidget {
  const _Landing({
    required this.onSignIn,
    required this.onLocale,
    required this.locale,
  });
  final VoidCallback? onSignIn;
  final ValueChanged<Locale> onLocale;
  final Locale locale;
  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(
      title: Text(context.t('appName')),
      actions: [_LanguageMenu(locale: locale, onChanged: onLocale)],
    ),
    body: Center(
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 520),
        child: SingleChildScrollView(
          padding: const EdgeInsets.all(32),
          child: Column(
            children: [
              Container(
                padding: const EdgeInsets.all(24),
                decoration: BoxDecoration(
                  color: Theme.of(context).colorScheme.primaryContainer,
                  borderRadius: BorderRadius.circular(24),
                ),
                child: const Icon(Icons.route, size: 72),
              ),
              const SizedBox(height: 32),
              Text(
                context.t('signInTitle'),
                textAlign: TextAlign.center,
                style: Theme.of(context).textTheme.headlineMedium,
              ),
              const SizedBox(height: 16),
              Text(context.t('signInMessage'), textAlign: TextAlign.center),
              const SizedBox(height: 24),
              if (onSignIn != null)
                FilledButton(
                  onPressed: onSignIn,
                  child: Text(context.t('authenticationRequired')),
                )
              else
                Text(context.t('authPending'), textAlign: TextAlign.center),
            ],
          ),
        ),
      ),
    ),
  );
}
