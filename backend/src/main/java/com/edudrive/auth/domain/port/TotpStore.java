package com.edudrive.auth.domain.port;

import com.edudrive.auth.domain.model.TotpState;
import java.util.List;
import java.util.UUID;

public interface TotpStore {
  TotpState state(UUID userId);

  /** Nouveau secret en attente de confirmation (TOTP désactivé tant qu'il n'est pas confirmé). */
  void savePending(UUID userId, String encryptedSecret);

  /** Active le TOTP et retient le pas du code de confirmation. */
  void enable(UUID userId, long step);

  /** Retient le pas s'il est plus récent que le dernier ; false si déjà utilisé (rejeu). */
  boolean acceptStep(UUID userId, long step);

  /** Retire secret, activation et codes de secours. */
  void reset(UUID userId);

  void replaceRecoveryCodes(UUID userId, List<String> hashes);

  /** Marque le code utilisé s'il existe et n'a pas servi ; false sinon. */
  boolean consumeRecoveryCode(UUID userId, String hash);

  int remainingRecoveryCodes(UUID userId);
}
