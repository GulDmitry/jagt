package dev.jagt.orchestrator.service.git;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Files and lines of a change. */
public record Totals(int files, int added, int removed) {

  public static final Totals NONE = new Totals(0, 0, 0);

  private static final Pattern FILES = Pattern.compile("(\\d+) files? changed");
  private static final Pattern ADDED = Pattern.compile("(\\d+) insertions?");
  private static final Pattern REMOVED = Pattern.compile("(\\d+) deletions?");

  static Totals ofShortstat(String shortstat) {
    return new Totals(count(FILES, shortstat), count(ADDED, shortstat), count(REMOVED, shortstat));
  }

  private static int count(Pattern pattern, String text) {
    Matcher found = pattern.matcher(text);
    return found.find() ? Integer.parseInt(found.group(1)) : 0;
  }
}
