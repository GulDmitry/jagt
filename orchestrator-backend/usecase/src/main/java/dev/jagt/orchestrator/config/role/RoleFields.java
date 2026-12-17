package dev.jagt.orchestrator.config.role;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class RoleFields {

  private RoleFields() {}

  static String text(Map<?, ?> document, String key) {
    Object value = document.get(key);
    if (value == null || String.valueOf(value).isBlank()) {
      throw new RoleInvalid("a role.yml names its " + key);
    }
    return String.valueOf(value);
  }

  static String word(Map<?, ?> document, String key, Set<String> vocabulary) {
    String value = text(document, key);
    if (!vocabulary.contains(value)) {
      throw new RoleInvalid(
          key + " is one of " + vocabulary.stream().sorted().toList() + ", not " + value);
    }
    return value;
  }

  static List<String> words(Map<?, ?> document, String key, Set<String> vocabulary) {
    List<String> words = strings(document, key);
    words.stream()
        .filter(word -> !vocabulary.contains(word))
        .findFirst()
        .ifPresent(unknown -> {
          throw new RoleInvalid(
              key + " is of " + vocabulary.stream().sorted().toList() + ", not " + unknown);
        });
    return words;
  }

  static Map<?, ?> map(Map<?, ?> document, String key) {
    return document.get(key) instanceof Map<?, ?> found ? found : Map.of();
  }

  static List<?> list(Map<?, ?> document, String key) {
    return document.get(key) instanceof List<?> found ? found : List.of();
  }

  static List<String> strings(Map<?, ?> document, String key) {
    List<String> strings = new ArrayList<>();
    list(document, key).forEach(item -> strings.add(String.valueOf(item)));
    return strings;
  }
}
