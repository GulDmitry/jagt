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
  }

  interface Typed {

    Reading<Boolean> open();

    int count();

    static Optional<String> parsed() {
      return Optional.empty();
    }
  }

  record Answer(Optional<String> tail) {}
}
