package dev.jagt.orchestrator.protocol;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/** The declared fields of one schema and which of them are required. */
final class SchemaFields {

  @Getter private final ObjectNode properties = JsonNodeFactory.instance.objectNode();

  @Getter private final List<String> required = new ArrayList<>();

  ObjectNode declare(String name, String type, boolean needed, @Nullable String describes) {
    ObjectNode field = properties.putObject(name);
    field.put("type", type);
    if (describes != null && !describes.isBlank()) {
      field.put("description", describes);
    }
    if (needed) {
      required.add(name);
    }
    return field;
  }
}
