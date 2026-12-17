package dev.jagt.orchestrator.command;

import java.util.Optional;

/** What gates a verb: who may run it, what is asked first, whether the model may propose it. */
public interface CommandPolicy {

  /** Why the Master never runs this command; empty where it may. */
  default Optional<String> whyNotTheArbiter() {
    return Optional.empty();
  }

  /** The one question a surface asks before running the verb; empty where it runs unasked. */
  default Optional<String> confirmation() {
    return Optional.empty();
  }

  /** What the palette's model is told about the verb; empty where it may not propose it. */
  default Optional<String> modelHint() {
    return Optional.empty();
  }
}
