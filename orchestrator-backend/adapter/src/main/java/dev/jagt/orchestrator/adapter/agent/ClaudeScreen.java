package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.task.text.AnsiEscapes;
import java.util.Optional;
import java.util.regex.Pattern;

/** What Claude's terminal screen shows: a typed draft, work in progress, a dialog left open. */
final class ClaudeScreen {

  private static final String PROMPT_MARK = "❯";
  private static final String INTERRUPT_HINT = "esc to interrupt";
  private static final String PERMISSION_ASK = "Do you want to ";
  private static final String PERMISSION_CANCEL = "Esc to cancel";
  private static final Pattern SPINNER_LINE =
      Pattern.compile("(?m)^\\s*[^\\p{L}\\p{N}\\s❯⏺>]\\s\\p{L}+…");
  private static final Pattern DIMMED = Pattern.compile("\u001b\\[2m.*?(?=\u001b\\[(?:0|22)?m|$)");

  private ClaudeScreen() {}

  /**
   * The input line is the last one opening with the prompt mark; a dimmed remainder is a
   * suggestion, not a draft.
   */
  static Optional<String> draft(String screen) {
    String draft = "";
    for (String line : screen.split("\n", 0)) {
      if (AnsiEscapes.strip(line).startsWith(PROMPT_MARK)) {
        String typed = line.substring(line.indexOf(PROMPT_MARK) + PROMPT_MARK.length());
        draft = AnsiEscapes.strip(DIMMED.matcher(typed).replaceAll(""));
      }
    }
    String typed = draft.replace('\u00a0', ' ').strip();
    return typed.isEmpty() ? Optional.empty() : Optional.of(typed);
  }

  static boolean working(String screen) {
    String plain = AnsiEscapes.strip(screen);
    return plain.contains(INTERRUPT_HINT) || SPINNER_LINE.matcher(plain).find();
  }

  static Optional<String> unansweredPrompt(String screen) {
    String shown = AnsiEscapes.strip(screen);
    if (SessionTexts.trustDialog("claude").stream().anyMatch(shown::contains)) {
      return Optional.of("waiting on the trust dialog");
    }
    if (SessionTexts.firstRunPrompt("claude").stream().anyMatch(shown::contains)) {
      return Optional.of("waiting on the first-run setup");
    }
    return shown.contains(PERMISSION_ASK) && shown.contains(PERMISSION_CANCEL)
        ? Optional.of("waiting on a permission dialog")
        : Optional.empty();
  }
}
