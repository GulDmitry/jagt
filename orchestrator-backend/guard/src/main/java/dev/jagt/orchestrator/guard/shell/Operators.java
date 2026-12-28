package dev.jagt.orchestrator.guard.shell;

import dev.jagt.orchestrator.guard.shell.Statement.Link;

/** The operators that end a command, redirect it or group commands. */
final class Operators {

  private static final String OPERATOR_CHARS = "<>&|-";
  private static final int LONGEST_OPERATOR = 3;

  private final Cursor cursor;
  private final CurrentWord word;
  private final StatementBuilder builder;
  private boolean inBackticks;

  Operators(Cursor cursor, CurrentWord word, StatementBuilder builder) {
    this.cursor = cursor;
    this.word = word;
    this.builder = builder;
  }

  void pipe() {
    boolean orList = cursor.skip('|');
    if (!orList) {
      cursor.skip('&');
    }
    builder.separate(orList ? Link.NONE : Link.PIPE);
  }

  void ampersand() {
    if (cursor.skip('>')) {
      builder.endWord();
      builder.redirect(">");
      return;
    }
    cursor.skip('&');
    builder.separate(Link.NONE);
  }

  void redirect(char first) {
    if (word.isDigits()) {
      word.clear();
    }
    builder.endWord();
    if (cursor.nextIsOneOf("(")) {
      return;
    }
    StringBuilder operator = new StringBuilder().append(first);
    while (operator.length() < LONGEST_OPERATOR && cursor.nextIsOneOf(OPERATOR_CHARS)) {
      operator.append(cursor.next());
    }
    builder.redirect(operator.toString());
  }

  void open() {
    boolean substitution = word.isDollar();
    if (substitution) {
      word.clear();
    }
    builder.open(substitution);
  }

  void backtick() {
    inBackticks = !inBackticks;
    if (inBackticks) {
      builder.open(true);
    } else {
      builder.close();
    }
  }
}
