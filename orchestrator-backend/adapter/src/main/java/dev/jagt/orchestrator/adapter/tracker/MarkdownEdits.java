package dev.jagt.orchestrator.adapter.tracker;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One item of a Markdown checklist changed in place, every other line left as it was. */
final class MarkdownEdits {

  enum Box {
    KEEP,
    CHECKED,
    UNCHECKED
  }

  private static final Pattern BOX = Pattern.compile("^- \\[[ xX]\\]");

  private MarkdownEdits() {}

  /**
   * The text with the item's box set and {@code comment} appended to its body as quoted lines;
   * empty where {@code key} names no item.
   */
  static Optional<String> edited(String markdown, String key, Box box, String comment) {
    List<String> lines = new ArrayList<>(List.of(markdown.split("\\R", -1)));
    int start = itemLine(lines, key);
    if (start < 0) {
      return Optional.empty();
    }
    if (box != Box.KEEP) {
      lines.set(
          start,
          BOX.matcher(lines.get(start)).replaceFirst(box == Box.CHECKED ? "- [x]" : "- [ ]"));
    }
    if (!comment.isBlank()) {
      lines.addAll(bodyEnd(lines, start), comment.lines().map(line -> "  > " + line).toList());
    }
    return Optional.of(String.join(markdown.contains("\r\n") ? "\r\n" : "\n", lines));
  }

  private static int itemLine(List<String> lines, String key) {
    for (int at = 0; at < lines.size(); at++) {
      Matcher item = MarkdownItems.ITEM_LINE.matcher(lines.get(at));
      if (item.matches() && item.group(2).equalsIgnoreCase(key.strip())) {
        return at;
      }
    }
    return -1;
  }

  private static int bodyEnd(List<String> lines, int start) {
    int end = start + 1;
    while (end < lines.size() && !MarkdownItems.boundary(lines.get(end))) {
      end++;
    }
    while (end > start + 1 && lines.get(end - 1).isBlank()) {
      end--;
    }
    return end;
  }
}
