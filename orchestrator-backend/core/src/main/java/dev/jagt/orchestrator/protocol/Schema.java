package dev.jagt.orchestrator.protocol;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * One message's fields, declared in Java and rendered as the JSON Schema a caller is given.
 * Declared rather than reflected: what a field MEANS to whoever fills it is the half a type cannot
 * carry, and the compiler checks the enum values against the machine that holds them.
 *
 * <p>The rendering is the only copy. A schema written out by hand beside the code that reads the
 * fields drifts from it silently, which is the duplication this replaces.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class Schema implements Function<@Nullable String, Schema> {

  public enum Need {
    REQUIRED,
    OPTIONAL
  }

  private static final JsonMapper MAPPER = new JsonMapper();

  private final @Nullable String description;
  private final ObjectNode properties = MAPPER.createObjectNode();
  private final List<String> required = new ArrayList<>();

  public static Schema of(@Nullable String description) {
    return new Schema(description);
  }

  /**
   * A schema for an ANSWER: the model is told what to fill in by the prompt, so it carries no
   * description.
   */
  public static Schema answer() {
    return new Schema(null);
  }

  public Schema text(String name, @Nullable String describes) {
    declare(name, "string", Need.OPTIONAL, describes);
    return this;
  }

  public Schema field(String name, String type, Need need, @Nullable String describes) {
    declare(name, type, need, describes);
    return this;
  }

  /**
   * The values a field may carry, taken from whatever enumerates them, so the two cannot disagree.
   */
  public Schema choice(String name, Collection<?> values, Need need, @Nullable String describes) {
    ObjectNode field = declare(name, "string", need, describes);
    ArrayNode allowed = field.putArray("enum");
    values.forEach(value -> allowed.add(String.valueOf(value)));
    return this;
  }

  /** The form a fixed schema gives whoever asks: itself. */
  @Override
  public Schema apply(@Nullable String askedBy) {
    return this;
  }

  /** A copy offering of a field's values only those {@code values} hold: never a widening. */
  public Schema narrowing(String name, Collection<?> values) {
    JsonNode declared = properties.get(name);
    if (declared == null || !declared.has("enum")) {
      throw new IllegalArgumentException(name + " is no choice of this schema");
    }
    Set<String> kept = values.stream().map(String::valueOf).collect(Collectors.toSet());
    ArrayNode narrowed = MAPPER.createArrayNode();
    declared
        .path("enum")
        .forEach(value -> {
          if (kept.contains(value.asString())) {
            narrowed.add(value);
          }
        });
    Schema copy = new Schema(description);
    properties
        .properties()
        .forEach(entry -> copy.properties.set(entry.getKey(), entry.getValue().deepCopy()));
    copy.required.addAll(required);
    ((ObjectNode) copy.properties.get(name)).set("enum", narrowed);
    return copy;
  }

  /** A list of strings; an absent list and an empty one are the same answer. */
  public Schema texts(String name, Need need, @Nullable String describes) {
    ObjectNode field = declare(name, "array", need, describes);
    field.putObject("items").put("type", "string");
    return this;
  }

  /**
   * A list of objects, every one of {@code fields} a required string; a field {@code choices} names
   * takes only its values.
   */
  public Schema records(
      String name,
      @Nullable String describes,
      List<String> fields,
      Map<String, ? extends Collection<?>> choices) {
    ObjectNode item = declare(name, "array", Need.OPTIONAL, describes).putObject("items");
    item.put("type", "object");
    ObjectNode props = item.putObject("properties");
    ArrayNode names = item.putArray("required");
    fields.forEach(field -> {
      ObjectNode property = props.putObject(field).put("type", "string");
      if (choices.containsKey(field)) {
        ArrayNode allowed = property.putArray("enum");
        choices.get(field).forEach(value -> allowed.add(String.valueOf(value)));
      }
      names.add(field);
    });
    return this;
  }

  /** A string-to-string object, with examples because a shape is easier shown than described. */
  public Schema pairs(String name, @Nullable String describes, List<Map<String, String>> examples) {
    ObjectNode field = declare(name, "object", Need.OPTIONAL, describes);
    field.putObject("additionalProperties").put("type", "string");
    if (!examples.isEmpty()) {
      ArrayNode shown = field.putArray("examples");
      examples.forEach(example -> {
        ObjectNode entry = shown.addObject();
        example.forEach(entry::put);
      });
    }
    return this;
  }

  public String json() {
    ObjectNode root = MAPPER.createObjectNode();
    if (description != null) {
      root.put("description", description);
    }
    root.put("type", "object");
    root.set("properties", properties);
    ArrayNode names = root.putArray("required");
    required.forEach(names::add);
    // Compact: it rides in a command line and in every tools/list, and nobody reads it there.
    return root.toString();
  }

  private ObjectNode declare(String name, String type, Need need, @Nullable String describes) {
    ObjectNode field = properties.putObject(name);
    field.put("type", type);
    if (describes != null && !describes.isBlank()) {
      field.put("description", describes);
    }
    if (need == Need.REQUIRED) {
      required.add(name);
    }
    return field;
  }
}
