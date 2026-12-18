/// Trace du journal d'audit (lecture seule).
class AuditRecord {
  const AuditRecord({
    required this.id,
    required this.occurredAt,
    required this.actor,
    required this.actorIp,
    required this.module,
    required this.action,
    required this.entityType,
    required this.entityId,
    required this.oldValues,
    required this.newValues,
  });

  final String id;
  final DateTime occurredAt;

  /// Null pour une action du système ou d'un visiteur non connecté.
  final AuditActor? actor;
  final String? actorIp;
  final String module;
  final String action;
  final String? entityType;
  final String? entityId;
  final Object? oldValues;
  final Object? newValues;
}

class AuditActor {
  const AuditActor({required this.id, required this.name, required this.email, required this.role});

  final String id;
  final String? name;
  final String? email;
  final String? role;
}

class AuditFilter {
  const AuditFilter({
    this.from,
    this.to,
    this.actorId,
    this.module,
    this.action,
    this.entityType,
    this.entityId,
    this.page = 0,
    this.size = 20,
  });

  final DateTime? from;
  final DateTime? to;
  final String? actorId;
  final String? module;
  final String? action;
  final String? entityType;
  final String? entityId;
  final int page;
  final int size;
}

/// Valeurs proposées dans les filtres.
class AuditFacets {
  const AuditFacets({required this.modules, required this.actions, required this.entityTypes});

  final List<String> modules;
  final List<String> actions;
  final List<String> entityTypes;
}
