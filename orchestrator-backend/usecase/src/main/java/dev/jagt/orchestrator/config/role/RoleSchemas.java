package dev.jagt.orchestrator.config.role;

import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.Schema.Need;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class RoleSchemas {

  private RoleSchemas() {}

  static Schema of(Map<?, ?> document, String key) {
    Schema schema = Schema.answer();
    for (Object item : RoleFields.list(document, key)) {
      addField(schema, key, item);
    }
    return schema;
  }

  private static void addField(Schema schema, String key, Object item) {
    if (!(item instanceof Map<?, ?> field) || field.isEmpty()) {
      throw new RoleInvalid(key + ": every entry is a mapping naming one field");
    }
    if (field.containsKey("required")) {
      schema.field(String.valueOf(field.get("required")), "string", Need.REQUIRED, null);
    } else if (field.containsKey("text")) {
      schema.text(String.valueOf(field.get("text")), null);
    } else if (field.containsKey("texts")) {
      schema.texts(String.valueOf(field.get("texts")), Need.OPTIONAL, null);
    } else if (field.containsKey("records")) {
      schema.records(
          String.valueOf(field.get("records")),
          null,
          RoleFields.strings(field, "fields"),
          choices(field));
    } else {
      throw new RoleInvalid(
          key + ": an entry is required, text, texts or records, not " + field.keySet());
    }
  }

  private static Map<String, List<String>> choices(Map<?, ?> field) {
    Map<String, List<String>> choices = new LinkedHashMap<>();
    if (field.get("choices") instanceof Map<?, ?> named) {
      named.forEach((name, values) ->
          choices.put(String.valueOf(name), RoleFields.strings(Map.of("v", values), "v")));
    }
    return choices;
  }
}
