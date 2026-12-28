package dev.jagt.orchestrator.startup.instance;

import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.layout.Instance;
import java.util.Optional;

/** The problems a copy is refused with; the live instance is refused none. */
record CopyProblems(Instance instance) {

  boolean applies() {
    return !instance.isLive();
  }

  Optional<Problem> of(String key, String what) {
    return Optional.of(
        new Problem(
            key, key + " " + what + " (orchestrator.instance is '" + instance.name() + "')."));
  }
}
