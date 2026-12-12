package fitness.core.load;

import fitness.core.FitnessConfigException;
import fitness.core.Reason;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

final class ConfigDocument {

  private static final int TREE_DEPTH = 3;

  private ConfigDocument() {}

  static Map<String, Object> read(String yaml) {
    Map<String, Object> document = parse(yaml, "fitness.yml");
    if (!document.containsKey("extends")) {
      return document;
    }
    String name = Types.string("extends", document.get("extends"));
    return merge(parse(resource(name), name), document, TREE_DEPTH);
  }

  private static String resource(String name) {
    try (InputStream stream = ConfigDocument.class.getResourceAsStream("/" + name + ".yml")) {
      if (stream == null) {
        throw new FitnessConfigException(Reason.UNREADABLE, "extends");
      }
      return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new FitnessConfigException(Reason.UNREADABLE, "extends: " + name, e);
    }
  }

  private static Map<String, Object> parse(String yaml, String name) {
    LoaderOptions options = new LoaderOptions();
    options.setAllowDuplicateKeys(false);
    try {
      Object parsed = new Yaml(new SafeConstructor(options)).load(yaml);
      return parsed == null ? new LinkedHashMap<>() : Types.map(name, parsed);
    } catch (YAMLException e) {
      throw new FitnessConfigException(Reason.UNREADABLE, name, e);
    }
  }

  private static Map<String, Object> merge(
      Map<String, Object> base, Map<String, Object> overlay, int levels) {
    Map<String, Object> merged = new LinkedHashMap<>(base);
    overlay.forEach((key, value) -> {
      Object existing = merged.get(key);
      if (levels > 0 && existing instanceof Map<?, ?> && value instanceof Map<?, ?>) {
        merged.put(key, merge(Types.map(key, existing), Types.map(key, value), levels - 1));
      } else {
        merged.put(key, value);
      }
    });
    return merged;
  }
}
