package dev.jagt.orchestrator.adapter.herdr;

import java.io.IOException;
import java.io.InputStream;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** herdr's request schema as {@code herdr-request-schema.json} records it. */
final class HerdrSchemaModel {

  private final JsonNode schema;

  HerdrSchemaModel() throws IOException {
    try (InputStream resource = getClass().getResourceAsStream("/herdr-request-schema.json")) {
      schema = JsonMapper.builder().build().readTree(resource);
    }
  }

  @Nullable String invalid(String method, JsonNode params) {
    if (!schema.path("methods").has(method)) {
      return "unknown method " + method;
    }
    JsonNode definition =
        schema.path("params").path(schema.path("methods").path(method).asString(""));
    for (JsonNode required : definition.path("required")) {
      if (!params.has(required.asString(""))) {
        return method + " lacks " + required.asString("");
      }
    }
    for (String name : params.propertyNames()) {
      if (!definition.path("properties").has(name)) {
        return method + " has no parameter " + name;
      }
      String ref = definition.path("properties").path(name).path("$ref").asString("");
      JsonNode allowed =
          schema.path("params").path(ref.substring(ref.lastIndexOf('/') + 1)).path("enum");
      if (allowed.isArray() && allowed.valueStream().noneMatch(v -> v.equals(params.path(name)))) {
        return method + " parameter " + name + " is none of " + allowed;
      }
    }
    return null;
  }
}
