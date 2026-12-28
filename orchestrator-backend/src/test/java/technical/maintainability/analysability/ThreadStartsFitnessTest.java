package technical.maintainability.analysability;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.MainClasses;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ThreadStartsFitnessTest {

  @Test
  @Tag("scenario:engineering/a-mutable-static")
  void countsEachThreadStartedBesideJobsAndListeners() {
    var classes =
        MainClasses.CODE.stream()
            .filter(
                type -> "dev.jagt.orchestrator.adapter.tmux.ControlView".equals(type.getName()));

    assertThat(ThreadStartsFitness.startedOutsideJobsAndListeners(classes))
        .singleElement()
        .asString()
        .startsWith("dev.jagt.orchestrator.adapter.tmux.ControlView.begin starts a thread");
  }

  @Test
  @Tag("scenario:engineering/a-mutable-static")
  void countsNoThreadStartedInsideEventListenerClass() {
    var classes =
        MainClasses.CODE.stream()
            .filter(type ->
                "dev.jagt.orchestrator.adapter.herdr.events.HerdrEvents".equals(type.getName()));

    assertThat(ThreadStartsFitness.startedOutsideJobsAndListeners(classes)).isEmpty();
  }
}
