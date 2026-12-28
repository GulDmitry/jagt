package dev.jagt.orchestrator.port;

import dev.jagt.orchestrator.task.observe.Reading;

/** Whether a diagram's text parses. */
@FunctionalInterface
public interface DiagramCheck {

  /**
   * Parses the text of one fenced diagram, without its fence lines.
   *
   * @return {@code Read} holding the parser's first error line, {@code Gone} when the text parses,
   *     {@code Unreadable} where the parser could not run
   */
  Reading<String> firstError(String fence);
}
