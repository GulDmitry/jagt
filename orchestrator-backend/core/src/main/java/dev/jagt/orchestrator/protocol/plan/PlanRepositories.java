package dev.jagt.orchestrator.protocol.plan;

import dev.jagt.orchestrator.protocol.Violation;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The {@code ## Repositories} section of a plan for a task with several repositories or none: one
 * {@code - [changed] <key>} or {@code - [unaffected: <why>] <key>} item per repository of the task.
 */
public final class PlanRepositories {

  private static final int SEVERAL_PROJECTS = 2;
  private static final String FIELD = "plan.md repositories";
  private static final String HEADING = "## Repositories";
  private static final Pattern ITEM =
      Pattern.compile("- \\[(changed|unaffected: *[^\\]]*?\\S)] +(\\S+)\\s*");

  private PlanRepositories() {}

  public static List<Violation> violationsIn(String plan, List<String> projects) {
    if (projects.isEmpty()) {
      return changedIn(plan).isEmpty()
          ? List.of(
              new Violation(
                  FIELD,
                  "add a `"
                      + HEADING
                      + "` section naming at least one `- [changed] <key>` per project this task"
                      + " changes"))
          : List.of();
    }
    if (projects.size() < SEVERAL_PROJECTS) {
      return List.of();
    }
    List<Violation> violations = new ArrayList<>();
    Set<String> listed = new LinkedHashSet<>();
    PlanSection section = PlanSection.under(HEADING, plan);
    for (String line : section.items()) {
      itemViolation(line, projects, listed).ifPresent(violations::add);
    }
    if (section.found()) {
      projects.stream()
          .filter(project -> !listed.contains(project))
          .forEach(project -> addUnlisted(violations, project));
    } else {
      violations.add(
          new Violation(
              FIELD,
              "add a `"
                  + HEADING
                  + "` section with one `- [changed] <key>` or"
                  + " `- [unaffected: <why>] <key>` item per repository: "
                  + String.join(", ", projects)));
    }
    return List.copyOf(violations);
  }

  private static void addUnlisted(List<Violation> violations, String project) {
    violations.add(
        new Violation(
            FIELD,
            "list `"
                + project
                + "` under `"
                + HEADING
                + "` as `- [changed] "
                + project
                + "` or `- [unaffected: <why>] "
                + project
                + "`"));
  }

  /** The keys among {@code projects} the section tags {@code unaffected}, in the plan's order. */
  public static List<String> unaffectedIn(String plan, List<String> projects) {
    return itemsIn(plan).stream()
        .filter(item -> item.group(1).startsWith("unaffected"))
        .map(item -> item.group(2))
        .filter(projects::contains)
        .toList();
  }

  /** The keys the section tags {@code changed}, in the plan's order, configured or not. */
  public static List<String> changedIn(String plan) {
    return itemsIn(plan).stream()
        .filter(item -> "changed".equals(item.group(1)))
        .map(item -> item.group(2))
        .toList();
  }

  private static List<Matcher> itemsIn(String plan) {
    List<Matcher> items = new ArrayList<>();
    for (String line : PlanSection.under(HEADING, plan).lines()) {
      Matcher item = ITEM.matcher(line);
      if (item.matches()) {
        items.add(item);
      }
    }
    return items;
  }

  private static Optional<Violation> itemViolation(
      String line, List<String> projects, Set<String> listed) {
    Matcher item = ITEM.matcher(line);
    if (!item.matches()) {
      return Optional.of(
          new Violation(
              FIELD,
              "`"
                  + line
                  + "` carries no tag: write `- [changed] <key>`"
                  + " or `- [unaffected: <why>] <key>`"));
    }
    String key = item.group(2);
    if (!projects.contains(key)) {
      return Optional.of(
          new Violation(
              FIELD,
              "`"
                  + key
                  + "` is no repository of this task: list only "
                  + String.join(", ", projects)));
    }
    listed.add(key);
    return Optional.empty();
  }
}
