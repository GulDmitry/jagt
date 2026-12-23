package dev.jagt.orchestrator.protocol;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** The declared fields of one {@link Schema} and which of them are required. */
final class SchemaFields {

  private static final JsonMapper MAPPER = new JsonMapper();

  @Getter private final ObjectNode properties = MAPPER.createObjectNode();

  @Getter private final List<String> required = new ArrayList<>();

  ObjectNode declare(String name, String type, Schema.Need need, @Nullable String describes) {
    ObjectNode field = properties.putObject(name);
    field.put("type", type);
    if (describes != null && !describes.isBlank()) {
      field.put("description", describes);
    }
    if (need == Schema.Need.REQUIRED) {
      required.add(name);
    }
    return field;
  }
}
