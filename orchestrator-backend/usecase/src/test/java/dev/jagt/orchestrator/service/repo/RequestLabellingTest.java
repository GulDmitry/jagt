package dev.jagt.orchestrator.service.repo;

import static dev.jagt.orchestrator.service.repo.TestRequestLabelsConfigBuilder.requestLabelsConfig;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.RoundKey;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:git/the-three-events")
class RequestLabellingTest {

  private final CodeHost host = mock(CodeHost.class, _ -> Answer.unavailable());
  private final TaskStateBuilder reviewed =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
          .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")));

  @Test
  void stoppedTaskGetsTheLabelsOfItsTriggerOnEachRequest() {
    RequestLabelling labelling =
        new RequestLabelling(
            host,
            requestLabelsConfig()
                .withLabels(Map.of("stopped.ships", List.of("stop:ships", "needs-human")))
                .build());

    labelling.stopped(reviewed.build(), new TaskStop(TaskStop.Trigger.SHIPS, 1L, "evidence"));

    verify(host).labelRequest("proj", "http://mr/1", List.of("stop:ships", "needs-human"));
  }

  @Test
  void stopOfTriggerTheProjectNamesNoLabelsForCostsNoCall() {
    RequestLabelling labelling =
        new RequestLabelling(
            host,
            requestLabelsConfig()
                .withLabels(Map.of("stopped.ships", List.of("stop:ships")))
                .build());

    labelling.stopped(reviewed.build(), new TaskStop(TaskStop.Trigger.ROUNDS, 1L, "evidence"));

    verifyNoInteractions(host);
  }

  @Test
  void projectWithNoRequestLabelsCostsNoCallWhenTaskStops() {
    RequestLabelling labelling = new RequestLabelling(host, requestLabelsConfig().build());

    labelling.stopped(reviewed.build(), new TaskStop(TaskStop.Trigger.SHIPS, 1L, "evidence"));

    verifyNoInteractions(host);
  }

  @Test
  void mergedRequestGetsItsLabelsWhereNoRoundAskedChange() {
    RequestLabelling labelling =
        new RequestLabelling(
            host,
            requestLabelsConfig().withLabels(Map.of("merged", List.of("clean-merge"))).build());
    TaskState task =
        reviewed
            .round(rb ->
                rb.trail(
                    new RoundTrail(
                        List.of(new RoundTrail.Round(1_000, 0, "d1", RoundKey.stored("head abc"))),
                        0)))
            .build();

    labelling.merged(task, "proj");

    verify(host).labelRequest("proj", "http://mr/1", List.of("clean-merge"));
  }

  @Test
  void mergedRequestOfOneProjectLabelsNoRequestOfAnother() {
    RequestLabelling labelling =
        new RequestLabelling(
            host,
            requestLabelsConfig().withLabels(Map.of("merged", List.of("clean-merge"))).build());
    TaskState task =
        reviewed
            .repos(
                List.of(
                    TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1"),
                    TaskRepo.of("other", "/wt2").withMrUrl("http://mr/2")))
            .build();

    labelling.merged(task, "proj");

    verify(host).labelRequest("proj", "http://mr/1", List.of("clean-merge"));
    verifyNoMoreInteractions(host);
  }

  @Test
  void mergedRequestGetsNoLabelAfterRoundThatAskedChange() {
    RequestLabelling labelling =
        new RequestLabelling(
            host,
            requestLabelsConfig().withLabels(Map.of("merged", List.of("clean-merge"))).build());
    TaskState task =
        reviewed
            .round(rb ->
                rb.trail(
                    new RoundTrail(
                        List.of(new RoundTrail.Round(1_000, 2, "d1", RoundKey.stored("thread n1"))),
                        0)))
            .build();

    labelling.merged(task, "proj");

    verifyNoInteractions(host);
  }

  @Test
  void refusalOfTheHostStopsNothing() {
    when(host.labelRequest(anyString(), anyString(), anyList()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "label not found"));
    RequestLabelling labelling =
        new RequestLabelling(
            host,
            requestLabelsConfig()
                .withLabels(Map.of("stopped.ships", List.of("stop:ships")))
                .build());
    TaskState task = reviewed.build();

    assertThatNoException()
        .isThrownBy(
            () -> labelling.stopped(task, new TaskStop(TaskStop.Trigger.SHIPS, 1L, "evidence")));
  }
}
