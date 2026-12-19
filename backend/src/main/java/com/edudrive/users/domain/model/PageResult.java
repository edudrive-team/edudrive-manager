package com.edudrive.users.domain.model;

import java.util.List;
import java.util.function.Function;

/** Une page de résultats, sans dépendre de Spring Data. */
public record PageResult<T>(List<T> items, long total, int page, int size) {
  public <R> PageResult<R> map(Function<T, R> mapper) {
    return new PageResult<>(items.stream().map(mapper).toList(), total, page, size);
  }
}
