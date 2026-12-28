package technical.maintainability.modularity;

import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

interface FlawedPorts {

  interface Guessing {

    Optional<String> tail();

    OptionalLong stamp();

    boolean open();

    List<String> names();

    Map<String, String> heads();

    int count();

    long printedAt();

    double ratio();

    Phase phase();
  }

  enum Phase {
    RUNNING,
    DEAD
  }

  interface Typed {

    Reading<Boolean> open();

    Reading<Phase> phase();

    static Optional<String> parsed() {
      return Optional.empty();
    }
  }

  record Answer(Optional<String> tail) {}
}
