package dev.jagt.orchestrator.config.source;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * Expands {@code ${VAR}}, {@code ${VAR:default}} and {@code ${file:/path}} in a loaded document's
 * strings, then lets every {@code JAGT__a__b=value} variable set the key {@code a.b}.
 */
@RequiredArgsConstructor
public class ConfigResolver {

  private static final String FILE = "file:";
  private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]+)}");
  private static final Pattern FILE_PLACEHOLDER = Pattern.compile("\\$\\{file:([^}]+)}");

  private final ConfigInputs inputs;

  public Resolution resolve(@Nullable Object document) {
    Map<String, String> environment = inputs.environment();
    Map<String, @Nullable String> variables = new HashMap<>();
    Map<Path, String> files = new HashMap<>();
    @Nullable Object expanded =
        ConfigPlaceholders.expand(
            document,
            "",
            (key, text) ->
                ConfigPlaceholders.replace(
                    PLACEHOLDER,
                    text,
                    inner -> valueOf(key, inner, environment, variables, files)));
    Map<String, String> overrides = EnvOverrides.overridesIn(environment);
    @Nullable Object result =
        overrides.isEmpty() ? expanded : EnvOverrides.applied(expanded, overrides);
    return new Resolution(result, variables, files, overrides);
  }

  public boolean holds(Resolution seen) {
    Map<String, String> environment = inputs.environment();
    return seen.variables().entrySet().stream()
            .allMatch(entry -> Objects.equals(environment.get(entry.getKey()), entry.getValue()))
        && EnvOverrides.overridesIn(environment).equals(seen.overrides())
        && seen.files().entrySet().stream()
            .allMatch(entry -> entry.getValue().equals(contentOrNull(entry.getKey())));
  }

  /** Only {@code ${file:…}}, the form Spring's own placeholders do not know. */
  public String expandFiles(String key, String text) {
    return ConfigPlaceholders.replace(
        FILE_PLACEHOLDER, text, inner -> contentOf(key, FILE + inner, inner, new HashMap<>()));
  }

  /** Dotted key to value, the way a binder reads its keys. */
  public Map<String, String> dottedOverrides() {
    Map<String, String> dotted = new TreeMap<>();
    EnvOverrides.overridesIn(inputs.environment())
        .forEach((name, value) -> dotted.put(String.join(".", EnvOverrides.path(name)), value));
    return dotted;
  }

  private String valueOf(
      String key,
      String inner,
      Map<String, String> environment,
      Map<String, @Nullable String> variables,
      Map<Path, String> files) {
    if (inner.startsWith(FILE)) {
      return contentOf(key, inner, inner.substring(FILE.length()), files);
    }
    int colon = inner.indexOf(':');
    String name = colon < 0 ? inner : inner.substring(0, colon);
    String value = environment.get(name);
    variables.put(name, value);
    if (value != null) {
      return value;
    }
    if (colon < 0) {
      throw new ConfigValueRefused(
          key,
          "variable " + name,
          "is not set and has no default: write ${" + name + ":default}",
          null);
    }
    return inner.substring(colon + 1);
  }

  private String contentOf(String key, String input, String file, Map<Path, String> files) {
    Path path = Path.of(file);
    try {
      String content = cut(inputs.read(path));
      files.put(path, content);
      return content;
    } catch (IOException unreadable) {
      throw new ConfigValueRefused(key, input, "cannot be read", unreadable);
    }
  }

  private @Nullable String contentOrNull(Path file) {
    try {
      return cut(inputs.read(file));
    } catch (IOException _) {
      return null;
    }
  }

  private static String cut(String content) {
    return content.endsWith("\r\n")
        ? content.substring(0, content.length() - 2)
        : content.endsWith("\n") ? content.substring(0, content.length() - 1) : content;
  }

  /** What a read depended on, so a later one can tell whether any of it moved. */
  public record Resolution(
      @Nullable Object document,
      Map<String, @Nullable String> variables,
      Map<Path, String> files,
      Map<String, String> overrides) {}
}
