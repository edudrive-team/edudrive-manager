package com.edudrive.booking.domain.port;

import com.edudrive.booking.domain.model.*;
import java.util.*;

public interface ChangeRequestRepository {
  Optional<ChangeRequest> find(UUID id);

  Optional<ChangeRequest> findForUpdate(UUID id);

  ChangeRequest save(ChangeRequest model);

  List<ChangeRequest> findPending();
}
