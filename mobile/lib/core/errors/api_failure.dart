class ApiFailure implements Exception {
  const ApiFailure(this.status, this.code, {this.fields = const {}});
  final int status;
  final String code;
  final Map<String, String> fields;
  bool get uncertain => status == 0;
  bool get stale => code == 'STALE_VERSION';
  String get messageKey => switch (status) {
    0 => 'networkError',
    400 => 'invalidData',
    401 => 'authenticationRequired',
    403 => 'accessDenied',
    404 => 'notFound',
    409 =>
      stale
          ? 'staleVersion'
          : code == 'ARBITRATION_REQUIRED'
          ? 'arbitrationRequired'
          : code == 'FLASH_CLOSED'
          ? 'flashTaken'
          : code == 'NOT_YOUR_TURN'
          ? 'invitationClosed'
          : 'conflict',
    422 => 'insufficientBalance',
    503 => 'serviceUnavailable',
    _ => 'unexpectedError',
  };
  @override
  String toString() => 'ApiFailure($status, $code)';
}
