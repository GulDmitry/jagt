package dev.jagt.orchestrator.service.project.setting;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ProjectSpans {

  private static final Pattern ROOT = Pattern.compile("(?m)^orchestrator:[ \\t]*(#.*)?$");

  private ProjectSpans() {}

  static Located locate(String file) {
    Matcher root = ROOT.matcher(file);
    if (!root.find()) {
      throw new IllegalArgumentException("jagt.yml holds no orchestrator: section");
    }
    String[] lines = file.substring(root.end()).split("\n", -1);
    int at = projectsAt(lines);
    if (at < 0) {
      throw new IllegalArgumentException(
          "jagt.yml holds no projects: under orchestrator: to add to");
    }
    String child = Objects.requireNonNull(ProjectLines.indent(lines[at]));
    return new Located(
        file.substring(0, root.end()), List.of(lines), at, child, entryIndent(lines, at, child));
  }

  static int projectsAt(String... lines) {
    String child = null;
    for (int i = 1; i < lines.length; i++) {
      String indent = ProjectLines.indent(lines[i]);
      if (indent == null) {
        continue;
      }
      if (indent.isEmpty()) {
        break;
      }
      if (child == null) {
        child = indent;
      }
      if (indent.equals(child) && lines[i].strip().matches("projects:\\s*(\\{\\s*})?\\s*(#.*)?")) {
        return i;
      }
    }
    return -1;
  }

  static String entryIndent(String[] lines, int at, String parent) {
    return Arrays.stream(lines, at + 1, lines.length)
        .map(ProjectLines::indent)
        .filter(indent -> indent != null)
        .findFirst()
        .map(indent -> indent.length() > parent.length() ? indent : parent + parent)
        .orElse(parent + parent);
  }

  /**
   * The lines of the project's block, where comment and blank lines before the next key belong to
   * that key.
   */
  static Span span(Located at, String key) {
    String[] lines = at.lines().toArray(String[]::new);
    int from = -1;
    int end = lines.length;
    for (int i = at.projectsAt() + 1; i < lines.length && end == lines.length; i++) {
      String indent = ProjectLines.indent(lines[i]);
      if (indent == null) {
        continue;
      }
      if (endsBlock(at, from >= 0, indent)) {
        end = i;
      } else if (from < 0 && startsBlock(at, lines[i], indent, key)) {
        from = i;
      }
    }
    if (from < 0) {
      throw new IllegalArgumentException(
          "jagt.yml holds no block for the project " + key + " to change");
    }
    return new Span(from, trimmedEnd(lines, from, end));
  }

  private static int trimmedEnd(String[] lines, int from, int end) {
    int trimmed = end;
    while (trimmed > from + 1 && ProjectLines.indent(lines[trimmed - 1]) == null) {
      trimmed--;
    }
    return trimmed;
  }

  private static boolean endsBlock(Located at, boolean inBlock, String indent) {
    return indent.length() <= at.parent().length()
        || (inBlock && indent.length() <= at.entryIndent().length());
  }

  private static boolean startsBlock(Located at, String line, String indent, String key) {
    return indent.equals(at.entryIndent()) && line.strip().startsWith(key + ":");
  }

  record Located(
      String head, List<String> lines, int projectsAt, String parent, String entryIndent) {}

  record Span(int from, int to) {}
}
