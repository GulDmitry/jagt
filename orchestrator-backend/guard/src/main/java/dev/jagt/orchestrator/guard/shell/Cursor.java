package dev.jagt.orchestrator.guard.shell;

import java.util.Optional;

/** A position in a shell text and the reads that move it. */
final class Cursor {

  private static final char NEWLINE = '\n';
  private static final char OPEN = '(';
  private static final char CLOSE = ')';

  private final String text;
  private int at;

  Cursor(String text) {
    this.text = text;
  }

  boolean more() {
    return at < text.length();
  }

  char next() {
    char c = text.charAt(at);
    at++;
    return c;
  }

  boolean nextIsOneOf(String chars) {
    return more() && chars.indexOf(text.charAt(at)) >= 0;
  }

  boolean skip(char c) {
    boolean found = nextIsOneOf(String.valueOf(c));
    if (found) {
      at++;
    }
    return found;
  }

  /** The text before the next {@code stop}, which is consumed; the rest when there is none. */
  String until(char stop) {
    int end = text.indexOf(stop, at);
    int limit = end < 0 ? text.length() : end;
    String taken = text.substring(at, limit);
    at = Math.min(limit + 1, text.length());
    return taken;
  }

  /** The text up to and including the next {@code stop}; empty, and nothing consumed, when none. */
  Optional<String> takeThrough(char stop) {
    int end = text.indexOf(stop, at);
    return end < 0 ? Optional.empty() : Optional.of(takeTo(end + 1));
  }

  /** The text from the parenthesis at the cursor through its match; empty when it never closes. */
  Optional<String> takeBalanced() {
    int depth = 0;
    for (int i = at; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == OPEN) {
        depth++;
      } else if (c == CLOSE) {
        depth--;
      }
      if (depth == 0) {
        return Optional.of(takeTo(i + 1));
      }
    }
    return Optional.empty();
  }

  void skipToLineEnd() {
    int end = text.indexOf(NEWLINE, at);
    at = end < 0 ? text.length() : end;
  }

  /** The lines up to one holding only the delimiter, which is consumed. */
  String linesUntil(String delimiter) {
    StringBuilder lines = new StringBuilder();
    while (more()) {
      String line = until(NEWLINE);
      if (line.strip().equals(delimiter)) {
        break;
      }
      lines.append(line).append(NEWLINE);
    }
    return lines.toString();
  }

  private String takeTo(int end) {
    String taken = text.substring(at, end);
    at = end;
    return taken;
  }
}
