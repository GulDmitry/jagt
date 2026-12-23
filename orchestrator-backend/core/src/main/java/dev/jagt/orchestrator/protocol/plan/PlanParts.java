package dev.jagt.orchestrator.protocol.plan;

import dev.jagt.orchestrator.protocol.Violation;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The {@code ## Parts} section of a plan: {@code - [<id>] <repo>: <slice>} items, each ending
 * {@code (after: <id>, ...)} where it waits for others. Items come first; a {@code ### <id>}
 * heading after them holds that part's contract.
 */
public final class PlanParts {

  private static final String FIELD = "plan.md parts";
  private static final String HEADING = "## Parts";
  private static final String DETAIL_HEADING = "### ";
  private static final Pattern ITEM =
      Pattern.compile(
          "- \\[([\\w.-]+)] +([^\\s:]+): +((?:(?!\\(after:).)*?\\S)"
              + "(?: +\\(after: *([\\w.-]+(?:, *[\\w.-]+)*)\\))?");

  private PlanParts() {}

  public static List<Part> partsIn(String plan) {
    return itemsOf(plan).stream().map(PlanParts::partOf).flatMap(Optional::stream).toList();
  }

  public static List<Violation> violationsIn(String plan, List<String> projects) {
    List<Violation> violations = new ArrayList<>();
    for (String line : itemsOf(plan)) {
      if (!ITEM.matcher(line).matches()) {
        violations.add(
            new Violation(
                FIELD,
                "`"
                    + line
                    + "` is no part: write `- [<id>] <repo>: <slice>`,"
                    + " ending `(after: <id>, ...)` where it waits"));
      }
    }
    List<Part> parts = partsIn(plan);
    violations.addAll(identityViolations(parts, projects));
    violations.addAll(cycleViolations(parts));
    return List.copyOf(violations);
  }

  private static List<String> itemsOf(String plan) {
    List<String> items = new ArrayList<>();
    for (String line : PlanSection.under(HEADING, plan).lines()) {
      if (line.startsWith(DETAIL_HEADING)) {
        break;
      }
      if (line.startsWith("- ")) {
        items.add(line);
      }
    }
    return items;
  }

  private static Optional<Part> partOf(String line) {
    Matcher item = ITEM.matcher(line);
    if (!item.matches()) {
      return Optional.empty();
    }
    List<String> after = item.group(4) == null ? List.of() : List.of(item.group(4).split(" *, *"));
    return Optional.of(new Part(item.group(1), item.group(2), item.group(3), after));
  }

  private static List<Violation> identityViolations(List<Part> parts, List<String> projects) {
    List<Violation> violations = new ArrayList<>();
    Set<String> ids = new HashSet<>();
    Set<String> known = new HashSet<>();
    parts.forEach(part -> known.add(part.id()));
    for (Part part : parts) {
      if (!ids.add(part.id())) {
        violations.add(violation(part, "repeats an id: give each part its own"));
      }
      if (!projects.contains(part.repo())) {
        violations.add(
            violation(
                part,
                "names `"
                    + part.repo()
                    + "`, no repository of this task: list only "
                    + String.join(", ", projects)));
      }
      part.after().stream()
          .filter(id -> !known.contains(id))
          .forEach(id -> violations.add(violation(part, "waits for `" + id + "`, no part")));
    }
    return violations;
  }

  private static List<Violation> cycleViolations(List<Part> parts) {
    Map<String, List<String>> waits = new LinkedHashMap<>();
    parts.forEach(part -> waits.putIfAbsent(part.id(), part.after()));
    return waits.keySet().stream()
        .filter(id -> reaches(id, id, waits, new HashSet<>()))
        .map(PlanParts::cycleViolation)
        .toList();
  }

  private static boolean reaches(
      String from, String target, Map<String, List<String>> waits, Set<String> seen) {
    for (String next : waits.getOrDefault(from, List.of())) {
      if (next.equals(target) || (seen.add(next) && reaches(next, target, waits, seen))) {
        return true;
      }
    }
    return false;
  }

  private static Violation cycleViolation(String id) {
    return new Violation(FIELD, "part `" + id + "` waits on itself through a cycle of `after`");
  }

  private static Violation violation(Part part, String what) {
    return new Violation(FIELD, "part `" + part.id() + "` " + what);
  }

  /** One part: its slice, and the ids of the parts that must end before it opens. */
  public record Part(String id, String repo, String slice, List<String> after) {}
}
