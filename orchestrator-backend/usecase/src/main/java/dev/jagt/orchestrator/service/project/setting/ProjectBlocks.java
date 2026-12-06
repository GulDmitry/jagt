package dev.jagt.orchestrator.service.project.setting;

import dev.jagt.orchestrator.service.project.ProjectSetup;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

/**
 * One block per project under {@code orchestrator.projects}, edited as lines: every line outside
 * the block stays, and an inline entry is first rewritten as a block.
 */
public final class ProjectBlocks {

  private static final JsonMapper JSON = new JsonMapper();
  private static final List<String> PROJECTS = List.of("orchestrator", "projects");
  private static final int BLOCK_CAPACITY = 256;

  private ProjectBlocks() {}

  /**
   * The file with the entry first under the {@code projects:} that is a direct child of {@code
   * orchestrator:}.
   */
  public static String inserted(
      String raw, ProjectSetup.Entry entry, Path path, boolean keptLocally) {
    String file = SettingLines.blocked(raw, PROJECTS);
    ProjectSpans.Located at = ProjectSpans.locate(file);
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
  public static String replaced(String raw, ProjectSetup.Entry entry, Path path) {
    String file = SettingLines.blocked(raw, projectAt(entry.key()));
    ProjectSpans.Located at = ProjectSpans.locate(file);
    ProjectSpans.Span span = ProjectSpans.span(at, entry.key());
    String[] lines = at.lines().toArray(String[]::new);
    if (!lines[span.from()].strip().matches(Pattern.quote(entry.key()) + ":\\s*(#.*)?")) {
      throw new IllegalArgumentException(entry.key() + " is not a block of keys in jagt.yml");
    }
    String step = at.entryIndent().substring(at.parent().length());
    String child = ProjectLines.childIndent(lines, span, at.entryIndent() + step);
    List<String> result = new ArrayList<>(List.of(lines).subList(0, span.from() + 1));
    result.addAll(List.of(managed(child, entry, path).split("\n")));
    result.addAll(ProjectLines.kept(lines, span, child));
    result.addAll(List.of(lines).subList(span.to(), lines.length));
    return at.head() + String.join("\n", result);
  }

  /** The file without the project's block. */
  public static String removed(String raw, String key) {
    String file = SettingLines.blocked(raw, projectAt(key));
    ProjectSpans.Located at = ProjectSpans.locate(file);
    ProjectSpans.Span span = ProjectSpans.span(at, key);
    List<String> result = new ArrayList<>(at.lines().subList(0, span.from()));
    result.addAll(at.lines().subList(span.to(), at.lines().size()));
    return at.head() + String.join("\n", result);
  }

  private static List<String> projectAt(String key) {
    List<String> path = new ArrayList<>(PROJECTS);
    path.add(key);
    return path;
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
}
