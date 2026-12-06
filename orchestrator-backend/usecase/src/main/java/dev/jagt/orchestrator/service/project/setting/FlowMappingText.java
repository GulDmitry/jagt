package dev.jagt.orchestrator.service.project.setting;

import java.util.ArrayList;
import java.util.List;

final class FlowMappingText {

  static final String STEP = "  ";

  private FlowMappingText() {}

  static void block(String mapping, String indent, List<String> into) {
    for (String item : items(mapping.substring(1, mapping.length() - 1))) {
      int colon = item.indexOf(':');
      if (colon < 0) {
        throw new IllegalArgumentException("An inline entry cannot be read: " + item.strip());
      }
      String key = item.substring(0, colon).strip().replaceAll("^[\"']|[\"']$", "");
      String value = item.substring(colon + 1).strip();
      if (value.startsWith("{") && !"{}".equals(value.replace(" ", ""))) {
        into.add(indent + key + ":");
        block(value, indent + STEP, into);
      } else {
        into.add(indent + key + ":" + (value.isEmpty() ? "" : " " + value));
      }
    }
  }

  private static List<String> items(String body) {
    boolean[] inside = quoted(body);
    List<String> items = new ArrayList<>();
    int start = 0;
    int depth = 0;
    for (int i = 0; i < body.length(); i++) {
      if (inside[i]) {
        continue;
      }
      char c = body.charAt(i);
      depth += delta(c);
      if (c == ',' && depth == 0) {
        items.add(body.substring(start, i));
        start = i + 1;
      }
    }
    if (!body.substring(start).isBlank()) {
      items.add(body.substring(start));
    }
    return items;
  }

  private static int delta(char c) {
    if (c == '{' || c == '[') {
      return 1;
    }
    return c == '}' || c == ']' ? -1 : 0;
  }

  private static boolean[] quoted(String text) {
    boolean[] inside = new boolean[text.length()];
    char quote = 0;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (quote == 0 && (c == '"' || c == '\'')) {
        quote = c;
        inside[i] = true;
      } else if (quote != 0) {
        inside[i] = true;
        quote =
            text.charAt(i) == quote && (quote == '\'' || text.charAt(i - 1) != '\\') ? 0 : quote;
      }
    }
    return inside;
  }

  static int commentAt(String rest) {
    boolean[] inside = quoted(rest);
    for (int i = 0; i < rest.length(); i++) {
      if (!inside[i]
          && rest.charAt(i) == '#'
          && (i == 0 || Character.isWhitespace(rest.charAt(i - 1)))) {
        return i;
      }
    }
    return rest.length();
  }

  static boolean isNote(String line) {
    return line.isBlank() || line.strip().startsWith("#");
  }

  static String indent(String line) {
    return line.substring(0, line.length() - line.stripLeading().length());
  }
}
