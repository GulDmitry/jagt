package dev.jagt.orchestrator.service.verify;

import java.util.List;
import java.util.stream.Collectors;

/** A project's required checks, held against a verify run's output and a task's unverified list. */
public final class RequiredChecks {

  private RequiredChecks() {}

  /** The required names {@code output} does not contain. */
  public static List<String> withoutOutput(List<String> required, String output) {
    return required.stream().filter(name -> !output.contains(name)).toList();
  }

  /** The required names the task still lists as unverified. */
  public static List<String> notRun(List<String> required, List<String> unverified) {
    return required.stream().filter(unverified::contains).toList();
  }

  public static String named(List<String> names) {
    return names.stream().map(name -> "`" + name + "`").collect(Collectors.joining(", "));
  }
}
