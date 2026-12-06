package dev.jagt.orchestrator.service.project.setting;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

final class ProjectLines {

  private static final Pattern LEADING = Pattern.compile("^( *)\\S");

  private static final Set<String> MANAGED =
      Set.of(
          "path", "baseBranch", "deployBranch", "verifyCommand", "about", "labels", "humanPaths");

  private ProjectLines() {}

  static String childIndent(String[] lines, ProjectSpans.Span span, String fallback) {
    for (int i = span.from() + 1; i < span.to(); i++) {
      String indent = indent(lines[i]);
      if (indent != null) {
        return indent;
      }
    }
    return fallback;
  }

  /**
   * The block's lines the form does not edit, with a managed key's own lines and its continuation
   * dropped.
   */
  static List<String> kept(String[] lines, ProjectSpans.Span span, String child) {
    List<String> kept = new ArrayList<>();
    boolean dropping = false;
    for (int i = span.from() + 1; i < span.to(); i++) {
      String indent = indent(lines[i]);
      boolean continuation =
          indent != null
              && (indent.length() > child.length()
                  || (indent.equals(child) && lines[i].strip().startsWith("- ")));
      if (dropping && continuation) {
        continue;
      }
      dropping = indent != null && indent.equals(child) && MANAGED.contains(keyOf(lines[i]));
      if (!dropping) {
        kept.add(lines[i]);
      }
    }
    return kept;
  }

  private static String keyOf(String line) {
    int colon = line.indexOf(':');
    return colon < 0 ? "" : line.substring(0, colon).strip();
  }

  /** The leading spaces of a line that holds a key, or null for a blank or comment line. */
  static @Nullable String indent(String line) {
    Matcher leading = LEADING.matcher(line);
    return leading.find() && !line.strip().startsWith("#") ? leading.group(1) : null;
  }
}
