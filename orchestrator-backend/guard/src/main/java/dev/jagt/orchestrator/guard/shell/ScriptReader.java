package dev.jagt.orchestrator.guard.shell;

import dev.jagt.orchestrator.guard.shell.Statement.Link;
import java.util.List;
import java.util.Map;

/** Reads a shell text into statements, one character at a time through a table of its operators. */
final class ScriptReader {

  private static final char NEWLINE = '\n';

  private final Cursor cursor;
  private final CurrentWord word = new CurrentWord();
  private final StatementBuilder builder;
  private final Map<Character, Runnable> handlers;

  ScriptReader(String text) {
    cursor = new Cursor(text);
    builder = new StatementBuilder(word, script -> new ScriptReader(script).read());
    Quotes quotes = new Quotes(cursor, word, builder);
    Operators operators = new Operators(cursor, word, builder);
    handlers =
        Map.ofEntries(
            on('\'', quotes::single),
            on('"', quotes::doubled),
            on('\\', this::escaped),
            on(' ', builder::endWord),
            on('\t', builder::endWord),
            on('\r', builder::endWord),
            on(NEWLINE, () -> builder.newline(cursor::linesUntil)),
            on(';', () -> builder.separate(Link.NONE)),
            on(')', builder::close),
            on('|', operators::pipe),
            on('&', operators::ampersand),
            on('>', () -> operators.redirect('>')),
            on('<', () -> operators.redirect('<')),
            on('(', operators::open),
            on('`', operators::backtick),
            on('#', this::comment));
  }

  List<Statement> read() {
    while (cursor.more()) {
      char c = cursor.next();
      handlers.getOrDefault(c, () -> word.append(c)).run();
    }
    return builder.finish();
  }

  private static Map.Entry<Character, Runnable> on(char c, Runnable action) {
    return Map.entry(c, action);
  }

  private void escaped() {
    if (cursor.more()) {
      char c = cursor.next();
      if (c != NEWLINE) {
        word.append(c);
      }
    }
  }

  private void comment() {
    if (word.isStarted()) {
      word.append('#');
    } else {
      cursor.skipToLineEnd();
    }
  }
}
