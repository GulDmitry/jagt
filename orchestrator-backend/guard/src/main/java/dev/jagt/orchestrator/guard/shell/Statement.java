package dev.jagt.orchestrator.guard.shell;

import java.util.List;

/**
 * One simple command of a shell text: its words with quotes removed, the files it redirects output
 * to, the body of a here-document it reads, and how the command before it feeds it.
 */
public record Statement(List<String> words, List<String> redirects, String heredoc, Link link) {

  Statement withHeredoc(String body) {
    return new Statement(words, redirects, body, link);
  }

  Statement withLink(Link linked) {
    return new Statement(words, redirects, heredoc, linked);
  }

  /** How the previous statement feeds this one. */
  public enum Link {
    NONE,
    PIPE,
    SUBSTITUTION
  }
}
