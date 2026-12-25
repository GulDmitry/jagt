package dev.jagt.orchestrator.protocol.plan;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The {@code ## Files} section of a plan: one {@code - <path> [— <why>]} item per file approval
 * lets the session create or change, a path ending in {@code /} naming a folder. A plan without the
 * section lists no files; no line of it is a violation.
 */
public final class PlanFiles {

  private static final String HEADING = "## Files";
  private static final Pattern ITEM = Pattern.compile("- +`?([^\\s`]+)`?(?:\\s.*)?");

  private PlanFiles() {}

  public static Read of(String plan) {
    List<String> paths =
        PlanSection.under(HEADING, plan).items().stream()
            .map(ITEM::matcher)
            .filter(Matcher::matches)
            .map(item -> item.group(1))
            .toList();
    return new Read(paths);
  }

  /** {@code paths} is empty where the plan lists none. */
  public record Read(List<String> paths) {

    public boolean listed() {
      return !paths.isEmpty();
    }

    public boolean covers(String changed) {
      return paths.stream()
          .anyMatch(
              path -> path.equals(changed) || (path.endsWith("/") && changed.startsWith(path)));
    }
  }
}
