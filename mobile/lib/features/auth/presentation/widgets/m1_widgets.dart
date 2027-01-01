import 'package:flutter/services.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../../booking/presentation/state/async_controller.dart';
import '../../domain/entities/failure.dart';

/// Briques communes aux écrans de M1 (auth, forfaits, administration).

/// Clé de traduction pour un refus connu, ou null pour garder le message du serveur.
///
/// Les règles du domaine ont des codes stables : on les traduit. Les autres messages sont
/// rédigés par le serveur et restent dans sa langue.
String? failureKey(Object? error) {
  if (error is! DomainFailure) return 'm1.error.unexpected';
  if (error.isNetwork) return 'm1.error.network';
  if (error.isForbidden) return 'm1.error.forbidden';
  if (error.isUnauthenticated) return 'm1.error.session';
  return switch (error.code) {
    'CONTACT_REQUIRED' => 'm1.error.contactRequired',
    'WEAK_PASSWORD' => 'm1.error.weakPassword',
    'INVALID_CODE' => 'm1.auth.error.invalidCode',
    'CODE_RECENTLY_SENT' => 'm1.contact.tooSoon',
    'CONTACT_NOT_CONFIRMED' => 'm1.contact.notConfirmed',
    'NO_PENDING_CONTACT' => 'm1.contact.nonePending',
    'ACCOUNT_NOT_VERIFIED' => 'm1.invitation.notActivated',
    'NOT_PENDING' => 'm1.invitation.notPending',
    'CODE_DELIVERY_UNAVAILABLE' => 'm1.auth.error.deliveryUnavailable',
    'REASON_REQUIRED' => 'm1.error.reasonRequired',
    'FILE_TOO_LARGE' => 'm1.error.fileTooLarge',
    'UNSUPPORTED_FILE_TYPE' => 'm1.error.fileType',
    'EXPIRY_NOT_ALLOWED' => 'm1.error.expiryNotAllowed',
    'INVALID_TOTP_FORMAT' => 'm1.error.totpFormat',
    'STALE_VERSION' => 'm1.error.stale',
    'CONTACT_ALREADY_USED' => 'm1.error.accountExists',
    'INVALID_PHONE' => 'm1.error.invalidPhone',
    'INVALID_NAME' when error.fields.containsKey('firstName') => 'm1.error.invalidFirstName',
    'INVALID_NAME' when error.fields.containsKey('lastName') => 'm1.error.invalidLastName',
    'INVALID_IDENTIFIER' => 'm1.auth.error.invalidIdentifier',
    'INVALID_REFERENT' => 'm1.error.referent',
    'INVALID_EXTENSION' => 'm1.error.extension',
    'START_IN_PAST' || 'START_TOO_FAR' => 'm1.error.startDate',
    'DOCUMENT_EXPIRED' || 'INVALID_EXPIRY' => 'm1.error.documentExpiry',
    'DUPLICATE_DOCUMENT' => 'm1.error.duplicateDocument',
    'FILE_TYPE_NOT_ALLOWED' => 'm1.error.fileType',
    'OFFER_NOT_FOUND' => 'm1.offer.notFound',
    'OFFER_NAME_TAKEN' => 'm1.error.offerName',
    'SAME_PASSWORD' => 'm1.error.samePassword',
    'INVALID_PASSWORD' => 'm1.error.currentPassword',
    'NO_PASSWORD' => 'm1.identity.noPassword',
    'PASSWORD_REQUIRED' => 'm1.identity.passwordRequired',
    'TEMPORARILY_LOCKED' => 'm1.auth.error.tooManyAttempts',
    'GOOGLE_REAUTH_REQUIRED' || 'GOOGLE_REAUTH_FAILED' => 'm1.identity.googleFailed',
    'GOOGLE_REAUTH_UNAVAILABLE' => 'm1.identity.googleUnavailable',
    'GOOGLE_CANCELLED' => 'm1.google.cancelled',
    'OWN_CONTACT_IN_PROFILE' => 'm1.identity.ownContact',
    'PASSWORD_CHANGED_ELSEWHERE' => 'm1.error.passwordElsewhere',
    'INVALID_PERIOD' => 'm1.error.datesOrder',
    'INVALID_EMAIL' => 'm1.create.invalidEmail',
    'UNKNOWN_CATEGORY' => 'm1.auth.error.unknownCategory',
    'LICENSE_CATEGORY_LOCKED' => 'm1.profile.categoryLocked',
    'INVALID_OPENING_HOURS' => 'm1.settings.rangeInvalid',
    'INVALID_MEETING_POINT' => 'm1.meeting.invalid',
    'INVALID_REMINDER_DAYS' => 'm1.settings.reminderDaysInvalid',
    'PERMISSION_LOCKED' => 'm1.roles.locked',
    'LAST_LICENSE_CATEGORY' => 'm1.settings.lastCategory',
    'VALIDATION_FAILED' when error.fields.containsKey('reason') => 'm1.error.reasonMin',
    'VALIDATION_FAILED' when error.fields.containsKey('minutes') => 'm1.error.adjustZero',
    'VALIDATION_FAILED' when error.fields.containsKey('newExpiresOn') => 'm1.error.extendAfter',
    'VALIDATION_FAILED' when error.fields.containsKey('to') => 'm1.error.datesOrder',
    _ => null,
  };
}

/// Message affiché pour un refus ou une panne, dans la langue de l'écran si possible.
String failureMessage(BuildContext context, Object? error) {
  final key = failureKey(error);
  return key != null ? context.t(key) : (error as DomainFailure).message;
}

/// Durée en minutes entières : « 12 h 30 », « 45 min », « 2 h » (unités traduites par [M1Format]).
String formatMinutes(int minutes, {String hour = 'h', String minute = 'min'}) {
  final sign = minutes < 0 ? '−' : '';
  final m = minutes.abs();
  if (m < 60) return '$sign$m $minute';
  final h = m ~/ 60, rest = m % 60;
  return rest == 0 ? '$sign$h $hour' : '$sign$h $hour ${rest.toString().padLeft(2, '0')}';
}

/// Mouvement signé : « +2 h », « −1 h 30 ».
String formatDelta(int minutes, {String hour = 'h', String minute = 'min'}) {
  final text = formatMinutes(minutes, hour: hour, minute: minute);
  return minutes > 0 ? '+$text' : text;
}

extension M1Format on BuildContext {
  String minutes(int value) => formatMinutes(value, hour: t('m1.unit.h'), minute: t('m1.unit.min'));

  String minutesDelta(int value) => formatDelta(value, hour: t('m1.unit.h'), minute: t('m1.unit.min'));
}

String formatDate(DateTime date) => DateFormat('dd/MM/yyyy').format(date);

String formatDateTime(DateTime instant) => DateFormat('dd/MM/yyyy HH:mm').format(instant.toLocal());

/// Texte sur une seule ligne, réduit s'il ne tient pas : en grands caractères, un libellé de champ
/// ou un titre reste entier au lieu de finir par « … ».
class FittedLabel extends StatelessWidget {
  const FittedLabel(this.text, {super.key});
  final String text;

  @override
  Widget build(BuildContext context) =>
      FittedBox(fit: BoxFit.scaleDown, alignment: AlignmentDirectional.centerStart, child: Text(text));
}

/// Chargement d'une donnée avec [AsyncController] (même gestion d'état que M2) :
/// indicateur, message d'erreur avec nouvel essai, puis [builder].
class M1AsyncView<T> extends StatefulWidget {
  const M1AsyncView({super.key, required this.load, required this.builder, this.identity = ''});

  final Future<T> Function() load;
  final Widget Function(BuildContext context, T data, Future<void> Function() reload) builder;

  /// Changer d'identité relance le chargement (ex. autre élève).
  final Object identity;

  @override
  State<M1AsyncView<T>> createState() => _M1AsyncViewState<T>();
}

class _M1AsyncViewState<T> extends State<M1AsyncView<T>> {
  final controller = AsyncController<T>();

  Future<void> reload() => controller.load(widget.load);

  @override
  void initState() {
    super.initState();
    reload();
  }

  @override
  void didUpdateWidget(covariant M1AsyncView<T> old) {
    super.didUpdateWidget(old);
    if (old.identity != widget.identity) reload();
  }

  @override
  void dispose() {
    controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) {
          // Un rechargement garde l'ancien contenu affiché (RefreshIndicator montre l'attente).
          if (controller.error != null && !controller.loading) {
            return FailureView(error: controller.error!, onRetry: reload);
          }
          if (controller.loading && controller.data == null) {
            return Center(
              child: Padding(
                padding: const EdgeInsets.all(32),
                child: CircularProgressIndicator(semanticsLabel: context.t('m1.loading')),
              ),
            );
          }
          return widget.builder(context, controller.data as T, reload);
        },
      );
}

class FailureView extends StatelessWidget {
  const FailureView({super.key, required this.error, this.onRetry});
  final Object error;
  final VoidCallback? onRetry;

  @override
  Widget build(BuildContext context) => Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.info_outline, size: 32),
              const SizedBox(height: 12),
              Text(failureMessage(context, error), textAlign: TextAlign.center),
              if (onRetry != null)
                Padding(
                  padding: const EdgeInsets.only(top: 12),
                  child: OutlinedButton.icon(
                    onPressed: onRetry,
                    icon: const Icon(Icons.refresh),
                    label: Text(context.t('m1.retry')),
                  ),
                ),
            ],
          ),
        ),
      );
}

/// Nombre entier de [min] à [max] ; [check] ajoute un contrôle une fois ces bornes respectées.
class NumberField extends StatelessWidget {
  const NumberField({
    super.key,
    required this.controller,
    required this.label,
    required this.enabled,
    this.min = 0,
    required this.max,
    this.check,
  });

  final TextEditingController controller;
  final String label;
  final bool enabled;
  final int min, max;
  final String? Function(int value)? check;

  @override
  Widget build(BuildContext context) => TextFormField(
        controller: controller,
        readOnly: !enabled,
        keyboardType: TextInputType.number,
        inputFormatters: [FilteringTextInputFormatter.digitsOnly],
        decoration: InputDecoration(label: FittedLabel(label), errorMaxLines: 3),
        validator: (v) {
          final n = int.tryParse(v ?? '');
          if (n == null || n < min || n > max) return context.t('m1.error.number', {'min': '$min', 'max': '$max'});
          return check?.call(n);
        },
      );
}

/// Texte vide centré (« Aucun élève trouvé »...).
class EmptyView extends StatelessWidget {
  const EmptyView(this.message, {super.key, this.icon = Icons.inbox_outlined});
  final String message;
  final IconData icon;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.all(32),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(icon, size: 40, color: Theme.of(context).colorScheme.outline),
            const SizedBox(height: 12),
            Text(message, textAlign: TextAlign.center),
          ],
        ),
      );
}
