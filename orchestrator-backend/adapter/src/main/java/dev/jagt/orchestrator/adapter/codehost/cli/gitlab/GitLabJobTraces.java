package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** What a job's trace says of how far the runner got. */
final class GitLabJobTraces {

  private static final Pattern SECTION = Pattern.compile("section_start:\\d+:(\\w+)");
  private static final String SCRIPT = "step_script";
  private static final Set<String> BEFORE_SCRIPT =
      Set.of("prepare_executor", "prepare_script", "get_sources", "restore_cache");

  private GitLabJobTraces() {}

  /** A trace that opened a section before the script step and never opened the script step. */
  static boolean endedBeforeScript(String trace) {
    Set<String> opened =
        SECTION.matcher(trace).results().map(GitLabJobTraces::name).collect(Collectors.toSet());
    return !opened.contains(SCRIPT) && opened.stream().anyMatch(BEFORE_SCRIPT::contains);
  }

  private static String name(MatchResult section) {
    return section.group(1);
  }
}
