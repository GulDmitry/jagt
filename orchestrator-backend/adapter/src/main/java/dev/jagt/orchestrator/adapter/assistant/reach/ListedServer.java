package dev.jagt.orchestrator.adapter.assistant.reach;

import java.util.Optional;

record ListedServer(String name, String status) {

  /**
   * A server line reads {@code <name>: <how it starts> - <marker> <verdict> — <detail>}, or it is
   * not one.
   */
  static Optional<ListedServer> parse(String line) {
    int named = line.indexOf(": ");
    int verdictAt = markedVerdict(line);
    if (named < 0 || verdictAt < named) {
      return Optional.empty();
    }
    String verdict = line.substring(verdictAt + 3).trim();
    int detail = verdict.indexOf(" — ");
    String status = detail < 0 ? verdict : verdict.substring(0, detail);
    return Optional.of(
        new ListedServer(line.substring(0, named), status.trim().replaceFirst("^[^\\p{L}]+", "")));
  }

  /**
   * The tick / cross / bang the CLI prints is what separates a server line from any other line
   * carrying {@code " - "}, a failure detail included.
   */
  private static int markedVerdict(String line) {
    for (int at = line.lastIndexOf(" - "); at >= 0; at = line.lastIndexOf(" - ", at - 1)) {
      String rest = line.substring(at + 3).stripLeading();
      if (!rest.isEmpty() && !Character.isLetterOrDigit(rest.charAt(0))) {
        return at;
      }
    }
    return -1;
  }
}
