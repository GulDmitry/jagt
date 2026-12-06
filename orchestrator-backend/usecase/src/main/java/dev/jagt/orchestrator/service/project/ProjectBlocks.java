package dev.jagt.orchestrator.service.project;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

/**
 * One block per project under {@code orchestrator.projects}, edited as lines: every line outside
 * the block stays, and an inline entry is first rewritten as a block.
 */
final class ProjectBlocks {

  private static final Pattern ROOT = Pattern.compile("(?m)^orchestrator:[ \\t]*(#.*)?$");
  private static final Pattern LEADING = Pattern.compile("^( *)\\S");
  private static final Set<String> MANAGED =
      Set.of(
          "path", "baseBranch", "deployBranch", "verifyCommand", "about", "labels", "humanPaths");
  private static final JsonMapper JSON = new JsonMapper();
  private static final List<String> PROJECTS = List.of("orchestrator", "projects");
  private static final int BLOCK_CAPACITY = 256;

  private ProjectBlocks() {}

  /**
   * The file with the entry first under the {@code projects:} that is a direct child of {@code
   * orchestrator:}.
   */
  static String inserted(String raw, ProjectSetup.Entry entry, Path path, boolean keptLocally) {
    String file = SettingLines.blocked(raw, PROJECTS);
    Located at = locate(file);
    String[] lines = at.lines().toArray(String[]::new);
    String step = at.entryIndent().substring(at.parent().length());
    lines[at.projectsAt()] =
        at.parent()
            + "projects:\n"
            + (at.entryIndent()
                    + entry.key()
                    + ":\n"
                    + managed(at.entryIndent() + step, entry, path)
                    + (keptLocally ? at.entryIndent() + step + "remote: \"none\"\n" : ""))
                .stripTrailing();
    return at.head() + String.join("\n", lines);
  }

  /**
   * The file with the managed keys of the project's block rewritten; its other keys and comments
   * stay.
   */
  static String replaced(String raw, ProjectSetup.Entry entry, Path path) {
    String file = SettingLines.blocked(raw, projectAt(entry.key()));
    Located at = locate(file);
    Span span = span(at, entry.key());
    String[] lines = at.lines().toArray(String[]::new);
    if (!lines[span.from()].strip().matches(Pattern.quote(entry.key()) + ":\\s*(#.*)?")) {
      throw new IllegalArgumentException(entry.key() + " is not a block of keys in jagt.yml");
    }
    String step = at.entryIndent().substring(at.parent().length());
    String child = childIndent(lines, span, at.entryIndent() + step);
    List<String> result = new ArrayList<>(List.of(lines).subList(0, span.from() + 1));
    result.addAll(List.of(managed(child, entry, path).split("\n")));
    result.addAll(kept(lines, span, child));
    result.addAll(List.of(lines).subList(span.to(), lines.length));
    return at.head() + String.join("\n", result);
  }

  /** The file without the project's block. */
  static String removed(String raw, String key) {
    String file = SettingLines.blocked(raw, projectAt(key));
    Located at = locate(file);
    Span span = span(at, key);
    List<String> result = new ArrayList<>(at.lines().subList(0, span.from()));
    result.addAll(at.lines().subList(span.to(), at.lines().size()));
    return at.head() + String.join("\n", result);
  }

  private static List<String> projectAt(String key) {
    List<String> path = new ArrayList<>(PROJECTS);
    path.add(key);
    return path;
  }

  private static Located locate(String file) {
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
    String child = Objects.requireNonNull(indent(lines[at]));
    return new Located(
        file.substring(0, root.end()), List.of(lines), at, child, entryIndent(lines, at, child));
  }

  private static int projectsAt(String[] lines) {
    String child = null;
    for (int i = 1; i < lines.length; i++) {
      String indent = indent(lines[i]);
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

  private static String entryIndent(String[] lines, int at, String parent) {
    return Arrays.stream(lines, at + 1, lines.length)
        .map(ProjectBlocks::indent)
        .filter(indent -> indent != null)
        .findFirst()
        .map(indent -> indent.length() > parent.length() ? indent : parent + parent)
        .orElse(parent + parent);
  }

  /**
   * The lines of the project's block, where comment and blank lines before the next key belong to
   * that key.
   */
  private static Span span(Located at, String key) {
    String[] lines = at.lines().toArray(String[]::new);
    int from = -1;
    int end = lines.length;
    for (int i = at.projectsAt() + 1; i < lines.length && end == lines.length; i++) {
      String indent = indent(lines[i]);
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
    while (trimmed > from + 1 && indent(lines[trimmed - 1]) == null) {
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

  private static String childIndent(String[] lines, Span span, String fallback) {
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
  private static List<String> kept(String[] lines, Span span, String child) {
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
  private static @Nullable String indent(String line) {
    Matcher leading = LEADING.matcher(line);
    return leading.find() && !line.strip().startsWith("#") ? leading.group(1) : null;
  }

  private static String managed(String inner, ProjectSetup.Entry entry, Path path) {
    StringBuilder block =
        new StringBuilder(BLOCK_CAPACITY)
            .append(inner)
            .append("path: ")
            .append(JSON.writeValueAsString(path.toString()))
            .append('\n')
            .append(inner)
            .append("baseBranch: ")
            .append(JSON.writeValueAsString(entry.baseBranch()))
            .append('\n');
    field(block, inner, "deployBranch", entry.deployBranch(), given(entry.deployBranch()));
    field(block, inner, "verifyCommand", entry.verifyCommand(), given(entry.verifyCommand()));
    field(block, inner, "about", entry.about(), given(entry.about()));
    field(block, inner, "labels", entry.labels(), given(entry.labels()));
    field(block, inner, "humanPaths", entry.humanPaths(), given(entry.humanPaths()));
    return block.toString();
  }

  private static void field(
      StringBuilder block, String inner, String key, @Nullable Object value, boolean given) {
    if (given) {
      block
          .append(inner)
          .append(key)
          .append(": ")
          .append(JSON.writeValueAsString(value))
          .append('\n');
    }
  }

  private static boolean given(@Nullable String value) {
    return value != null && !value.isBlank();
  }

  private static boolean given(@Nullable List<String> value) {
    return value != null && !value.isEmpty();
  }

  private record Located(
      String head, List<String> lines, int projectsAt, String parent, String entryIndent) {}

  private record Span(int from, int to) {}
}
