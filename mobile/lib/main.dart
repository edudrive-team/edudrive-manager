import 'package:material_ui/material_ui.dart';

import 'core/config/app_config.dart';
import 'core/config/session_bridge.dart';
import 'core/config/m1_wiring.dart';
import 'core/config/m2_wiring.dart';
import 'planning_app.dart';
import 'features/auth/data/datasources/biometric_preferences.dart';
import 'features/auth/data/datasources/google_sign_in_identity.dart';
import 'features/auth/data/datasources/http_api_transport.dart';
import 'features/auth/data/datasources/local_biometric_authenticator.dart';
import 'features/auth/data/datasources/secure_session_store.dart';
import 'features/auth/presentation/pages/login_page.dart';
import 'features/auth/presentation/widgets/biometric_widgets.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final config = AppConfig.environment(), sessions = SessionBridge();
  final m1 = M1Wiring(
    http: HttpApiTransport(baseUrl: config.apiUrl),
    store: SecureSessionStore(),
    bridge: sessions,
    authenticator: LocalBiometricAuthenticator(),
    biometricPreferences: SecureBiometricPreferences(),
    google: GoogleSignInIdentity.environment(),
  );
  await m1.restore();
  runApp(
    EduDrivePlanningApp(
      sessions: sessions,
      signIn: (context, languageMenu) => BiometricGate(
        controller: m1.biometrics,
        login: LoginPage(auth: m1.auth, actions: [languageMenu]),
      ),
      composeM1: m1.compose,
      onSignOut: m1.logout,
      compose: (session) => composeM2(
        config: config,
        bridge: sessions,
        session: session,
        authorized: m1.authorized,
      ),
    ),
  );
}
