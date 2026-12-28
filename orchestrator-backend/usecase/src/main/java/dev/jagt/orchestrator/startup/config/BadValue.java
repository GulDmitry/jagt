package dev.jagt.orchestrator.startup.config;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** A written value of an enum key that names none of its constants, an empty one included. */
public record BadValue(String path, @Nullable String written, List<String> allowed) {

  /** The value refused, where it names no constant of {@code type} as Spring's lenient binding. */
  static Optional<BadValue> of(String path, @Nullable Object written, Class<?> type) {
    List<String> allowed =
        Arrays.stream(type.getEnumConstants())
            .map(constant -> ((Enum<?>) constant).name().toLowerCase(Locale.ROOT).replace('_', '-'))
            .toList();
    String text = written == null ? null : String.valueOf(written);
    boolean named =
        text != null && allowed.stream().map(BadValue::bare).anyMatch(bare(text)::equals);
    return named ? Optional.empty() : Optional.of(new BadValue(path, text, allowed));
  }

  public String sentence() {
    String shown = written == null || written.isBlank() ? "empty" : "'" + written + "'";
    return path + " is " + shown + ": use " + String.join(", ", allowed) + ".";
  }

  private static String bare(String word) {
    return word.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
  }
}
