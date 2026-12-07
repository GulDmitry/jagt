package dev.jagt.statechart;

import java.util.LinkedHashMap;
import java.util.Map;

final class PlainNames {

  private PlainNames() {}

  static Map<String, String> of(Map<String, Enum<?>> source) {
    Map<String, String> plain = new LinkedHashMap<>();
    source.forEach((key, state) -> plain.put(key, state.name()));
    return plain;
  }
}
