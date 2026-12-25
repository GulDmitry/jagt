package dev.jagt.orchestrator.guard.shell;

import dev.jagt.orchestrator.guard.shell.Statement.Link;
import java.util.ArrayList;
import java.util.List;

/** The simple command being read: words, the files it redirects to and its heredoc delimiter. */
final class Command {

  private final List<String> words = new ArrayList<>();
  private final List<String> redirects = new ArrayList<>();
  private String operator = "";
  private String delimiter = "";
  private int resumed;
  private Link link = Link.NONE;

  /** A finished word: an operand, or the target of the redirect operator just read. */
  void add(String word) {
    if (operator.isEmpty()) {
      words.add(word);
      return;
    }
    if (operator.startsWith("<<") && !operator.startsWith("<<<")) {
      delimiter = word;
    } else if (operator.startsWith(">") && !isDescriptor(word)) {
      redirects.add(word);
    }
    operator = "";
  }

  void redirectTo(String redirectOperator) {
    operator = redirectOperator;
  }

  void link(Link next) {
    link = next;
  }

  boolean isActive() {
    return words.size() > resumed || !redirects.isEmpty();
  }

  String delimiter() {
    return delimiter;
  }

  List<String> wordsSoFar() {
    return List.copyOf(words);
  }

  /** The words of the command a group interrupted, back in front of what follows the group. */
  void restore(List<String> interrupted) {
    words.addAll(interrupted);
    resumed = words.size();
  }

  /** Forgets what was read; the link to the next statement stays. */
  void reset() {
    operator = "";
    delimiter = "";
    resumed = 0;
    words.clear();
    redirects.clear();
  }

  Statement flush() {
    Statement statement = new Statement(List.copyOf(words), List.copyOf(redirects), "", link);
    reset();
    link = Link.NONE;
    return statement;
  }

  private boolean isDescriptor(String target) {
    return operator.endsWith("&")
        && ("-".equals(target) || target.chars().allMatch(Character::isDigit));
  }
}
