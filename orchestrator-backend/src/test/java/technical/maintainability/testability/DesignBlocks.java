package technical.maintainability.testability;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

final class DesignBlocks {

  private static final Pattern LIST_ITEM = Pattern.compile("^(?:- |\\d+\\. ).*");

  private DesignBlocks() {}

  static List<List<String>> blocks(List<String> lines) {
    List<List<String>> blocks = new ArrayList<>();
    List<String> current = new ArrayList<>();
    for (String line : lines) {
      if (line.isBlank() || line.startsWith("#") || line.startsWith("[←")) {
        flush(blocks, current);
      } else {
        if (startsBlock(current, line)) {
          flush(blocks, current);
        }
        current.add(line);
      }
    }
    flush(blocks, current);
    return blocks;
  }

  private static boolean startsBlock(List<String> current, String line) {
    if (current.isEmpty() || line.startsWith("<!--") || inComment(current)) {
      return false;
    }
    boolean table = current.get(0).startsWith("|");
    return LIST_ITEM.matcher(line).matches() || line.startsWith("|") != table;
  }

  private static boolean inComment(List<String> current) {
    String text = String.join("\n", current);
    return text.lastIndexOf("<!--") > text.lastIndexOf("-->");
  }

  private static void flush(List<List<String>> blocks, List<String> current) {
    if (!current.isEmpty()) {
      blocks.add(List.copyOf(current));
      current.clear();
    }
  }
}
