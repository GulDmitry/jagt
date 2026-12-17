package dev.jagt.orchestrator.stand;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class GhFlags {

  private static final Pattern PULL = Pattern.compile("/pull/(\\d+)");

  private GhFlags() {}

  static Map<String, String> fields(List<String> args) {
    Map<String, String> fields = new HashMap<>();
    for (int i = 0; i < args.size() - 1; i++) {
      String flag = args.get(i);
      String pair = args.get(i + 1);
      if (("-f".equals(flag) || "-F".equals(flag)) && pair.contains("=")) {
        fields.put(pair.substring(0, pair.indexOf('=')), pair.substring(pair.indexOf('=') + 1));
      }
    }
    return fields;
  }

  static String value(List<String> args, String flag) {
    int at = args.indexOf(flag);
    return at < 0 || at + 1 >= args.size() ? "" : args.get(at + 1);
  }

  static int pullOf(String url) {
    Matcher pull = PULL.matcher(url);
    if (!pull.find()) {
      throw new StandFailure("no pull request in " + url);
    }
    return Integer.parseInt(pull.group(1));
  }
}
