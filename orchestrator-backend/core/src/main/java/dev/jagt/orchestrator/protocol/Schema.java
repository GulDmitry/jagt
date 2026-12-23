package dev.jagt.orchestrator.protocol;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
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

  @Getter(AccessLevel.PACKAGE)
  private final @Nullable String description;

  @Getter(AccessLevel.PACKAGE)
  private final SchemaFields fields = new SchemaFields();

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
    fields.declare(name, "string", false, describes);
    return this;
  }

  public Schema field(String name, String type, Need need, @Nullable String describes) {
    fields.declare(name, type, need == Need.REQUIRED, describes);
    return this;
  }

  /**
   * The values a field may carry, taken from whatever enumerates them, so the two cannot disagree.
   */
  public Schema choice(String name, Collection<?> values, Need need, @Nullable String describes) {
    ObjectNode field = fields.declare(name, "string", need == Need.REQUIRED, describes);
    ArrayNode allowed = field.putArray("enum");
    values.forEach(value -> allowed.add(String.valueOf(value)));
    return this;
  }

  /** The form a fixed schema gives whoever asks: itself. */
  @Override
  public Schema apply(@Nullable String askedBy) {
    return this;
  }

  /** A list of strings; an absent list and an empty one are the same answer. */
  public Schema texts(String name, Need need, @Nullable String describes) {
    ObjectNode field = fields.declare(name, "array", need == Need.REQUIRED, describes);
    field.putObject("items").put("type", "string");
    return this;
  }

  /**
   * A list of objects, every one of {@code columns} a required string; a field {@code choices}
   * names takes only its values.
   */
  public Schema records(
      String name,
      @Nullable String describes,
      List<String> columns,
      Map<String, ? extends Collection<?>> choices) {
    ObjectNode item = fields.declare(name, "array", false, describes).putObject("items");
    item.put("type", "object");
    ObjectNode props = item.putObject("properties");
    ArrayNode names = item.putArray("required");
    columns.forEach(field -> {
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
    ObjectNode field = fields.declare(name, "object", false, describes);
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
    root.set("properties", fields.getProperties());
    ArrayNode names = root.putArray("required");
    fields.getRequired().forEach(names::add);
    // Compact: it rides in a command line and in every tools/list, and nobody reads it there.
    return root.toString();
  }
}
