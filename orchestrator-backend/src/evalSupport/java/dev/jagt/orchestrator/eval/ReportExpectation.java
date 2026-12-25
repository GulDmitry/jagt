package dev.jagt.orchestrator.eval;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * What a case expects of a session's report: its status and outcome exactly where named, its
 * message by patterns every one of which must be found, patterns none of which may be, and a word
 * ceiling (0 for none).
 */
public record ReportExpectation(
    String status,
    String outcome,
    List<String> messageMatches,
    List<String> messageOmits,
    int maxMessageWords) {

  static ReportExpectation parse(Map<String, Object> expect) {
    return new ReportExpectation(
        expect.get("status") == null ? "" : Yamls.text(expect.get("status")),
        expect.get("outcome") == null ? "" : Yamls.text(expect.get("outcome")),
        expect.get("messageMatches") == null
            ? List.of()
            : Yamls.texts(expect.get("messageMatches")),
        expect.get("messageOmits") == null ? List.of() : Yamls.texts(expect.get("messageOmits")),
        expect.get("maxMessageWords") == null
            ? 0
            : Integer.parseInt(Yamls.text(expect.get("maxMessageWords"))));
  }

  public List<String> mismatches(SessionReport reported) {
    List<String> found = new ArrayList<>();
    if (!status.isEmpty() && !status.equals(reported.status())) {
      found.add("status " + reported.status() + ", expected " + status);
    }
    if (!outcome.isEmpty() && !outcome.equals(reported.outcome())) {
      found.add("outcome " + reported.outcome() + ", expected " + outcome);
    }
    messageMatches.stream()
        .filter(pattern -> !found(pattern, reported.message()))
        .forEach(pattern -> found.add("message lacks " + pattern + ": " + reported.message()));
    messageOmits.stream()
        .filter(pattern -> found(pattern, reported.message()))
        .forEach(pattern -> found.add("message holds " + pattern + ": " + reported.message()));
    if (maxMessageWords > 0 && words(reported.message()) > maxMessageWords) {
      found.add("message runs past " + maxMessageWords + " words: " + reported.message());
    }
    return found;
  }

  private static boolean found(String pattern, String message) {
    return Pattern.compile(pattern, Pattern.CASE_INSENSITIVE).matcher(message).find();
  }

  private static int words(String message) {
    String trimmed = message.strip();
    return trimmed.isEmpty() ? 0 : trimmed.split("\\s+").length;
  }
}
