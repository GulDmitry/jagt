package dev.jagt.orchestrator.guard.shell;

import java.util.Optional;

/** Quoted text: it joins the word as data, and a substitution inside double quotes is deferred. */
final class Quotes {

  private static final char QUOTE = '"';
  private static final char BACKSLASH = '\\';
  private static final char BACKTICK = '`';
  private static final char DOLLAR = '$';
  private static final String OPEN = "(";
  private static final String ESCAPABLE = "\"\\$`";

  private final Cursor cursor;
  private final CurrentWord word;
  private final StatementBuilder builder;

  Quotes(Cursor cursor, CurrentWord word, StatementBuilder builder) {
    this.cursor = cursor;
    this.word = word;
    this.builder = builder;
  }

  void single() {
    word.append(cursor.until('\''));
  }

  void doubled() {
    word.append("");
    boolean open = true;
    while (open && cursor.more()) {
      open = inside(cursor.next());
    }
  }

  private boolean inside(char c) {
    if (c == QUOTE) {
      return false;
    }
    boolean escaped = c == BACKSLASH && cursor.nextIsOneOf(ESCAPABLE);
    word.append(escaped ? cursor.next() : c);
    if (!escaped && opensSubstitution(c)) {
      substitute(c);
    }
    return true;
  }

  private boolean opensSubstitution(char c) {
    return c == BACKTICK || (c == DOLLAR && cursor.nextIsOneOf(OPEN));
  }

  private void substitute(char opener) {
    boolean backtick = opener == BACKTICK;
    Optional<String> span = backtick ? cursor.takeThrough(BACKTICK) : cursor.takeBalanced();
    span.ifPresent(taken -> {
      word.append(taken);
      builder.defer(taken.substring(backtick ? 0 : 1, taken.length() - 1));
    });
  }
}
