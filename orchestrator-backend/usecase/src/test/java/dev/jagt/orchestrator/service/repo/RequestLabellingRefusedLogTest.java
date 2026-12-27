package dev.jagt.orchestrator.service.repo;

import static dev.jagt.orchestrator.service.repo.TestRequestLabelsConfigBuilder.requestLabelsConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RequestLabellingRefusedLogTest {

  private final CodeHost host = mock(CodeHost.class);
  private final RequestLabelling labelling =
      new RequestLabelling(
          host,
          requestLabelsConfig().withLabels(Map.of("stopped.ships", List.of("stop:ships"))).build());
  private final TaskState task =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
          .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
          .build();

  @Test
  void aLabelTheHostRefusesIsWarnedWithItsCauseAndTheRequest() {
    when(host.labelRequest(anyString(), anyString(), anyList()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "label does not exist"));

    try (FakeLogCapture log = new FakeLogCapture(RequestLabelling.class)) {
      labelling.stopped(task, new TaskStop(TaskStop.Trigger.SHIPS, 1L, "evidence"));

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel().toString()).isEqualTo("WARN");
            assertThat(event.getFormattedMessage()).isEqualTo("request label refused");
            assertThat(event.getKeyValuePairs().toString())
                .contains("label does not exist", "http://mr/1", "proj");
          });
    }
  }

  @Test
  void aLabelTheHostTookLogsNothing() {
    when(host.labelRequest(anyString(), anyString(), anyList()))
        .thenReturn(new Answer<>(Optional.of("ok"), TokenUsage.NONE));

    try (FakeLogCapture log = new FakeLogCapture(RequestLabelling.class)) {
      labelling.stopped(task, new TaskStop(TaskStop.Trigger.SHIPS, 1L, "evidence"));

      assertThat(log.events()).isEmpty();
    }
  }
}
