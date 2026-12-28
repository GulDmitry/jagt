package dev.jagt.orchestrator.job.merged;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.delivery.BranchRequests;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

class UnrecordedRequestsTest {

  private static final String REQUEST =
      "https://gitlab.example.invalid/acme/shop/-/merge_requests/3823";

  private final BranchRequests requests = mock(BranchRequests.class);
  private final TaskState handedBack =
      TaskStateBuilder.of("shop", "/wt", TaskStatus.REVIEW_PENDING).build();

  @TempDir private Path root;

  private StateService state;

  @BeforeEach
  void handedBackTask() {
    state = stateService().withRoot(root).build();
    state.putTask("ABC-42", handedBack);
  }

  static Stream<Arguments> hostAnswers() {
    return Stream.of(
        Arguments.of(REQUEST, TaskRepo.of("shop", "/wt"), REQUEST),
        Arguments.of(
            REQUEST,
            TaskRepo.of("shop", "/wt").withMrUrl("https://other.invalid/7"),
            "https://other.invalid/7"),
        Arguments.of("", TaskRepo.of("shop", "/wt"), null));
  }

  @ParameterizedTest
  @MethodSource("hostAnswers")
  @Tag("scenario:git/a-request-opened-with-an-mcp-tool")
  void recordsTheRequestTheHostHoldsFromTheBranchUnlessOneIsRecordedMeanwhile(
      String hostSays, TaskRepo stored, @Nullable String recorded) {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("shop", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(List.of(stored))
            .build());
    when(requests.unrecorded(eq(handedBack), eq("ABC-42"), any()))
        .thenReturn(Map.of("shop", new Reading.Read<>(hostSays)));

    new UnrecordedRequests(state, requests, new FakeClock()).record("ABC-42", handedBack);

    assertThat(state.task("ABC-42").orElseThrow().placement().mrUrl()).isEqualTo(recorded);
  }

  @Test
  void asksTheHostOnlyForPushedBranches() {
    ArgumentCaptor<Predicate<String>> skipped = ArgumentCaptor.captor();
    when(requests.unrecorded(eq(handedBack), eq("ABC-42"), skipped.capture())).thenReturn(Map.of());
    when(requests.pushed(TaskRepo.of("shop", "/wt"))).thenReturn(true);

    new UnrecordedRequests(state, requests, new FakeClock()).record("ABC-42", handedBack);

    assertThat(skipped.getValue()).rejects("shop").accepts("api");
  }

  @Test
  void asksNoHostForTaskStillAtWork() {
    TaskState working = TaskStateBuilder.of("shop", "/wt", TaskStatus.IN_PROGRESS).build();

    new UnrecordedRequests(state, requests, new FakeClock()).record("ABC-42", working);

    verifyNoInteractions(requests);
  }
}
