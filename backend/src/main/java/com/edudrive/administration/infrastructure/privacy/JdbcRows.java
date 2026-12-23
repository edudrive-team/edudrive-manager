package com.edudrive.administration.infrastructure.privacy;

import java.sql.Date;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lignes JDBC rendues sérialisables en JSON : dates ISO, UUID en texte, noms en camelCase. */
public final class JdbcRows {
  private JdbcRows() {}

  public static List<Map<String, Object>> clean(List<Map<String, Object>> rows) {
    return rows.stream().map(JdbcRows::clean).toList();
  }

  public static Map<String, Object> clean(Map<String, Object> row) {
    var out = new LinkedHashMap<String, Object>();
    row.forEach((k, v) -> out.put(camel(k), value(v)));
    return out;
  }

  private static Object value(Object v) {
    if (v instanceof Timestamp t) return t.toInstant().toString();
    if (v instanceof Date d) return d.toLocalDate().toString();
    if (v instanceof UUID u) return u.toString();
    return v;
  }

  private static String camel(String column) {
    var sb = new StringBuilder();
    boolean up = false;
    for (char c : column.toCharArray()) {
      if (c == '_') up = true;
      else {
        sb.append(up ? Character.toUpperCase(c) : c);
        up = false;
      }
    }
    return sb.toString();
  }
}
