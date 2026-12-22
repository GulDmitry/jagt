package technical.maintainability.modularity;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.task.observe.Coverage;
import dev.jagt.orchestrator.task.observe.Observation;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

interface FlawedObservations {

  sealed interface Textual extends Observation {}

  record Words(
      String tip,
      Optional<String> head,
      List<String> jobs,
      JsonNode body,
      int threads,
      Observation.Cause cause)
      implements Textual {
    @Override
    public Coverage coverage() {
      return Coverage.NONE;
    }
  }

  record Gone(Observation.Cause cause) implements Textual {
    @Override
    public Coverage coverage() {
      return Coverage.NONE;
    }
  }

  sealed interface Certain extends Observation {}

  record Counted(int threads) implements Certain {
    @Override
    public Coverage coverage() {
      return Coverage.NONE;
    }
  }

  final class Reader {
    Observation read(RoundReviewer reviewer) {
      return new Observation.Unread(Observation.Cause.FAILED);
    }
  }
}
