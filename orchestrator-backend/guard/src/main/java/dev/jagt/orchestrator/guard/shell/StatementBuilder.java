package dev.jagt.orchestrator.guard.shell;

import dev.jagt.orchestrator.guard.shell.Statement.Link;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * The statements read so far: it ends a word into the command, a command into a statement, and
 * keeps what a group interrupted and the here-document bodies a line break still owes.
 */
final class StatementBuilder {

  private final CurrentWord word;
  private final Function<String, List<Statement>> nested;
  private final Command command = new Command();
  private final List<Statement> statements = new ArrayList<>();
  private final List<Body> bodies = new ArrayList<>();
  private final List<String> substitutions = new ArrayList<>();
  private final Deque<List<String>> parents = new ArrayDeque<>();

  StatementBuilder(CurrentWord word, Function<String, List<Statement>> nested) {
    this.word = word;
    this.nested = nested;
  }

  void endWord() {
    word.take().ifPresent(command::add);
  }

  void redirect(String operator) {
    command.redirectTo(operator);
  }

  void separate(Link next) {
    endWord();
    endCommand();
    command.link(next);
  }

  /** A group opens; a substitution keeps the words before it for the rest of its command. */
  void open(boolean substitution) {
    parents.push(substitution ? command.wordsSoFar() : List.of());
    separate(substitution ? Link.SUBSTITUTION : Link.NONE);
  }

  void close() {
    separate(Link.NONE);
    if (!parents.isEmpty()) {
      command.restore(parents.pop());
    }
  }

  /** A script text inside quotes, read as statements once the command holding it ends. */
  void defer(String script) {
    substitutions.add(script);
  }

  void newline(UnaryOperator<String> bodyReader) {
    endWord();
    endCommand();
    for (Body body : bodies) {
      Statement current = statements.get(body.statement());
      statements.set(body.statement(), current.withHeredoc(bodyReader.apply(body.delimiter())));
    }
    bodies.clear();
  }

  List<Statement> finish() {
    endWord();
    endCommand();
    return statements;
  }

  private void endCommand() {
    if (command.isActive()) {
      if (!command.delimiter().isEmpty()) {
        bodies.add(new Body(statements.size(), command.delimiter()));
      }
      statements.add(command.flush());
      readSubstitutions();
    }
    command.reset();
  }

  private void readSubstitutions() {
    for (String script : substitutions) {
      List<Statement> read = nested.apply(script);
      if (!read.isEmpty()) {
        statements.add(read.getFirst().withLink(Link.SUBSTITUTION));
        statements.addAll(read.subList(1, read.size()));
      }
    }
    substitutions.clear();
  }

  private record Body(int statement, String delimiter) {}
}
