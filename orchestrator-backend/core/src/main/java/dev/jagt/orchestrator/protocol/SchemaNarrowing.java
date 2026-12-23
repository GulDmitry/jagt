package dev.jagt.orchestrator.protocol;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** A copy of a {@link Schema} offering of a choice's values only those given: never a widening. */
public final class SchemaNarrowing {

  private SchemaNarrowing() {}

  public static Schema of(Schema schema, String name, Collection<?> values) {
    JsonNode declared = schema.getFields().getProperties().get(name);
    if (declared == null || !declared.has("enum")) {
      throw new IllegalArgumentException(name + " is no choice of this schema");
    }
    Set<String> kept = values.stream().map(String::valueOf).collect(Collectors.toSet());
    Schema copy = Schema.of(schema.getDescription());
    ObjectNode copied = copy.getFields().getProperties();
    schema
        .getFields()
        .getProperties()
        .properties()
        .forEach(entry -> copied.set(entry.getKey(), entry.getValue().deepCopy()));
    copy.getFields().getRequired().addAll(schema.getFields().getRequired());
    ArrayNode narrowed = copied.arrayNode();
    declared
        .path("enum")
        .forEach(value -> {
          if (kept.contains(value.asString())) {
            narrowed.add(value);
          }
        });
    ((ObjectNode) copied.get(name)).set("enum", narrowed);
    return copy;
  }
}
