package dev.jagt.orchestrator.config.source;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

final class ConfigPlaceholders {

  private ConfigPlaceholders() {}

  static @Nullable Object expand(
      @Nullable Object node, String key, BiFunction<String, String, String> text) {
    if (node instanceof Map<?, ?> map) {
      Map<Object, @Nullable Object> copy = new LinkedHashMap<>();
      map.forEach((name, value) ->
          copy.put(
              name, expand(value, key.isEmpty() ? String.valueOf(name) : key + "." + name, text)));
      return copy;
    }
    if (node instanceof List<?> list) {
      List<@Nullable Object> copy = new ArrayList<>();
      for (int i = 0; i < list.size(); i++) {
        copy.add(expand(list.get(i), key + "[" + i + "]", text));
      }
      return copy;
    }
    return node instanceof String string ? text.apply(key, string) : node;
  }

  static String replace(Pattern pattern, String text, Function<String, String> value) {
    Matcher matcher = pattern.matcher(text);
    StringBuilder out = new StringBuilder();
    while (matcher.find()) {
      matcher.appendReplacement(out, Matcher.quoteReplacement(value.apply(matcher.group(1))));
    }
    return matcher.appendTail(out).toString();
  }
}
