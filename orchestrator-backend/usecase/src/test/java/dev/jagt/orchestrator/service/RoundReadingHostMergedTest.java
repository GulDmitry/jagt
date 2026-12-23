package dev.jagt.orchestrator.service;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.service.repo.OwedRequests;
import dev.jagt.orchestrator.service.review.ReviewRound;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class RoundReadingHostMergedTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  private final ReviewRound reviewRound = mock(ReviewRound.class);
  private final MergedRequests mergedRequests = mock(MergedRequests.class);

  @Test
  void squashMergedRequestIsSeenMergedByTheHostsWord(@TempDir Path root) {
    StateService state =
        new StateService(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(root.toString())
                        .withStateFile(root.resolve("state.json").toString()),
                    FakeHost.machine())
                .layout(),
            REDUCER,
            _ -> {});
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .ticket(tb -> tb.alias("a1"))
            .build());
    RoundReading reading =
        new RoundReading(
            state, reviewRound, mergedRequests, mock(OwedRequests.class), mock(UnreadRounds.class));
    when(reviewRound.read(new TaskProject("ABC-1", "proj"), "http://mr/1"))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new ReviewFacts(
                        new ReviewFacts.Request(true, false, true, false, 0),
                        new ReviewFacts.Pipeline("success", "", ""),
                        new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0))),
                TokenUsage.NONE));

    reading.read("ABC-1");

    verify(mergedRequests)
        .hostSaidMerged("ABC-1", "proj", new Generation(Generation.Kind.ROUND, "http://mr/1"));
  }

  @Test
  void roundIsApprovedWhenOnlyTheOpenRequestIsApproved(@TempDir Path root) {
    StateService state =
        new StateService(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(root.toString())
                        .withStateFile(root.resolve("state.json").toString()),
                    FakeHost.machine())
                .layout(),
            REDUCER,
            _ -> {});
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("api", "/wt-api", TaskStatus.REVIEWED)
            .repos(
                List.of(
                    new TaskRepo("api", "/wt-api", null, "http://mr/api", null, null),
                    new TaskRepo("specs", "/wt-specs", null, "http://mr/specs", true, true)))
            .ticket(tb -> tb.alias("a1"))
            .build());
    RoundReading reading =
        new RoundReading(
            state, reviewRound, mergedRequests, mock(OwedRequests.class), mock(UnreadRounds.class));
    when(reviewRound.read(new TaskProject("ABC-1", "api"), "http://mr/api"))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new ReviewFacts(
                        new ReviewFacts.Request(true, true, false, false, 0),
                        new ReviewFacts.Pipeline("success", "", ""),
                        new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0))),
                TokenUsage.NONE));
    when(reviewRound.read(new TaskProject("ABC-1", "specs"), "http://mr/specs"))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new ReviewFacts(
                        new ReviewFacts.Request(true, false, true, false, 0),
                        new ReviewFacts.Pipeline("success", "", ""),
                        new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0))),
                TokenUsage.NONE));
    when(reviewRound.roundIds(any(), any(), any()))
        .thenReturn(new RoundIds.Read(List.of(), Optional.empty(), List.of()));

    RoundReading.ReadOutcome outcome = reading.read("ABC-1");

    assertTrue(((RoundReading.Round) outcome).facts().request().approved());
  }
}
