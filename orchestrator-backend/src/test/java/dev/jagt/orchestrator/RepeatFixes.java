package dev.jagt.orchestrator;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class RepeatFixes {

  static final Instant RULE_START = Instant.parse("2026-12-23T04:06:43Z");
  static final Duration WINDOW = Duration.ofDays(14);

  private static final String RECORD = "\u001e";
  private static final String FIELD = "\u001f";
  private static final Pattern CLASS = Pattern.compile("(?m)^Class: (\\S.*)$");
  private static final Pattern WRITTEN = Pattern.compile("(?m)^Written: ([0-9a-f]{7,40})\\b");
  private static final Pattern STRUCTURE =
      Pattern.compile("(?mi)^Prevents: .*\\b(fitness row|rule test|type|\\w+Fitness)\\b");
  private static final Pattern REGISTER_EXIT =
      Pattern.compile("(?mi)^Prevents: .*\\bregister row\\b.*\\bopen\\b.*\\bproposal\\b");

  private RepeatFixes() {}

  static List<Fix> history() {
    return parse(
        RepositoryGit.output(
            "log",
            "--extended-regexp",
            "--grep=^Defect-family: [A-M]$",
            "--format=" + RECORD + "%H" + FIELD + "%cI" + FIELD + "%B"));
  }

  static List<Fix> parse(String log) {
    return Stream.of(log.split(RECORD))
        .filter(record -> !record.isBlank())
        .map(record -> record.split(FIELD, 3))
        .map(parts -> new Fix(parts[0].strip(), Instant.parse(parts[1].strip()), parts[2]))
        .toList();
  }

  static String repeat(Fix fix, List<Fix> history) {
    if (fix.date().isBefore(RULE_START) || !isRepeat(fix, history) || closesByStructure(fix)) {
      return "";
    }
    return fix.sha().substring(0, 9)
        + " repeats a fix of its class and its Prevents names no fitness row, rule test or type;"
        + " name one, or say the class's register row is open with a proposal";
  }

  private static boolean isRepeat(Fix fix, List<Fix> history) {
    return sameClassWithinWindow(fix, history) || writtenIsFix(fix, history);
  }

  private static boolean sameClassWithinWindow(Fix fix, List<Fix> history) {
    Matcher own = CLASS.matcher(fix.message());
    if (!own.find()) {
      return false;
    }
    String name = own.group(1).strip();
    return history.stream()
        .filter(other -> !other.sha().equals(fix.sha()))
        .filter(other -> !other.date().isAfter(fix.date()))
        .filter(other -> !other.date().isBefore(fix.date().minus(WINDOW)))
        .anyMatch(other -> classOf(other).equalsIgnoreCase(name));
  }

  private static String classOf(Fix fix) {
    Matcher matcher = CLASS.matcher(fix.message());
    return matcher.find() ? matcher.group(1).strip() : "";
  }

  private static boolean writtenIsFix(Fix fix, List<Fix> history) {
    Matcher written = WRITTEN.matcher(fix.message());
    return written.find()
        && history.stream().anyMatch(other -> other.sha().startsWith(written.group(1)));
  }

  private static boolean closesByStructure(Fix fix) {
    return STRUCTURE.matcher(fix.message()).find() || REGISTER_EXIT.matcher(fix.message()).find();
  }

  record Fix(String sha, Instant date, String message) {}
}
