package dev.jagt.orchestrator.service.gate;

import java.util.Optional;
import java.util.regex.Pattern;

/** A shell line that waits by polling: a loop whose body sleeps, or {@code watch}. */
final class PollLoops {

  private static final String BEFORE_WORD = "(?:^|[;&|(\"'\\s])";

  private static final Pattern LOOP_THAT_SLEEPS =
      Pattern.compile(
          "(?s)"
              + BEFORE_WORD
              + "(?:until|while|for)\\s(?:(?!(?:^|[;&|\\s])done(?:[;&|)\"'\\s]|$)).)*?"
              + BEFORE_WORD
              + "sleep\\s");

  private static final Pattern WATCH =
      Pattern.compile("(?m)(^|[;&|(])\\s*((sudo|exec|nohup)\\s+)?(\\S*/)?watch(\\s|$)");

  /** A shell run from the line reads its quoted text as code, so nothing of it is data. */
  private static final Pattern RUNS_QUOTED_CODE =
      Pattern.compile("(^|[;&|(\\s])((ba|z)?sh\\s+-[a-z]*c|eval)\\s");

  private static final Pattern HEREDOC =
      Pattern.compile("(?s)<<-?\\s*[\"']?(\\w+)[\"']?([^\\n]*)\\n.*?\\n[ \\t]*\\1(?=\\n|$)");

  private static final Pattern QUOTED = Pattern.compile("\"[^\"]*\"|'[^']*'");

  private PollLoops() {}

  static Optional<String> refusal(String line) {
    String code = RUNS_QUOTED_CODE.matcher(line).find() ? line : withoutData(line);
    if (LOOP_THAT_SLEEPS.matcher(code).find() || WATCH.matcher(code).find()) {
      return Optional.of(
          "jagt refuses a shell loop that sleeps, and watch: a wait that polls can outlive its"
              + " limit. Run the command once in the background and end the turn, its exit wakes"
              + " you, or give the call a timeout.");
    }
    return Optional.empty();
  }

  private static String withoutData(String line) {
    return QUOTED.matcher(HEREDOC.matcher(line).replaceAll("$2")).replaceAll("");
  }
}
