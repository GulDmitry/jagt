package dev.jagt.orchestrator.command;

/**
 * A command no task owns. Every surface reads this declaration instead of naming the verb itself.
 */
public interface GlobalCommand extends CommandPlacement, CommandPolicy {

  /** One line. */
  String hint();

  /**
   * The whole answer to what the model understood: {@code target} is the field it carried the
   * ticket or URL in, {@code reason} its own words. Only a verb with a {@link #modelHint()}.
   */
  default String runProposed(String target, String reason) {
    throw new UnsupportedOperationException(id() + " is never proposed by the model");
  }

  /** {@code tail} is what was typed after the verb, blank when nothing was. */
  String run(String tail);

  /** {@code body} is what a surface sent with the press, blank when it sent nothing. */
  default String run(String tail, String body) {
    return run(tail);
  }
}
