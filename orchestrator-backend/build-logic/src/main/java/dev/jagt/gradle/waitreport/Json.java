package dev.jagt.gradle.waitreport;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Reads a parsed JSON tree without casts: a missing or mistyped node reads as empty. */
final class Json {

  private Json() {}

  static @Nullable Object at(@Nullable Object node, String key) {
    return node instanceof Map<?, ?> object ? object.get(key) : null;
  }

  static List<?> list(@Nullable Object node) {
    return node instanceof List<?> array ? array : List.of();
  }

  static List<?> keys(@Nullable Object node) {
    return node instanceof Map<?, ?> object ? List.copyOf(object.keySet()) : List.of();
  }

  static long number(@Nullable Object node) {
    return node instanceof Number value ? value.longValue() : 0;
  }

  static String text(@Nullable Object node) {
    return node instanceof String value ? value : "";
  }
}
