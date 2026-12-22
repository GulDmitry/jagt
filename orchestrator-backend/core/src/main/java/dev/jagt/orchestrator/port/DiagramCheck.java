package dev.jagt.orchestrator.port;

import java.util.Optional;

/** Whether a diagram's text parses. */
@FunctionalInterface
public interface DiagramCheck {

  /**
   * Parses the text of one fenced diagram, without its fence lines.
   *
   * @return the parser's first error line, or empty when the text parses
   * @throws PortFailure where the parser could not run, so neither answer holds
   */
  Optional<String> firstError(String fence);
}
