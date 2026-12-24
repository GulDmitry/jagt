package dev.jagt.orchestrator.task.stop;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:git/the-three-events")
class RequestLabelsTest {

  @Test
  void eventNamingNoLabelHasNone() {
    RequestLabels labels = new RequestLabels(Map.of("opened", List.of("jagt")));

    assertThat(labels.on("merged")).isEmpty();
  }

  @Test
  void stopEventIsTheTriggerInLowerCase() {
    assertThat(RequestLabels.stopped(TaskStop.Trigger.UNCHANGED_FAILURE))
        .isEqualTo("stopped.unchanged_failure");
  }

  @Test
  void labelsOfStopTriggerAreReadBackByItsEvent() {
    RequestLabels labels =
        new RequestLabels(Map.of("stopped.unchanged_failure", List.of("stuck", "needs-human")));

    assertThat(labels.on(RequestLabels.stopped(TaskStop.Trigger.UNCHANGED_FAILURE)))
        .containsExactly("stuck", "needs-human");
  }

  @Test
  void keyNamingNoEventIsListedAmongTheUnknown() {
    RequestLabels labels =
        new RequestLabels(Map.of("opend", List.of("jagt"), "merged", List.of("clean")));

    assertThat(labels.unknownEvents()).containsExactly("opend");
  }
}
