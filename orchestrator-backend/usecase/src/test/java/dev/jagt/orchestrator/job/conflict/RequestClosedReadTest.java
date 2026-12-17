package dev.jagt.orchestrator.job.conflict;

import static dev.jagt.orchestrator.job.checker.TestTaskReducerBuilder.taskReducer;
import static dev.jagt.orchestrator.job.conflict.TestRequestAnswerBuilder.requestAnswer;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RequestClosedReadTest {

  @TempDir private java.nio.file.Path root;
  private final ReviewReader reader = mock(ReviewReader.class);
  private final MergedRequests merged = mock(MergedRequests.class);
  private final TaskRepo alpha =
      new TaskRepo("alpha", "/alpha-wt", "git@host:g/alpha.git", "http://mr/alpha");
  private final TaskRepo beta =
      new TaskRepo("beta", "/beta-wt", "git@host:g/beta.git", "http://mr/beta");
  private final TaskState opened =
      taskReducer()
          .build()
          .deploys()
          .deployStepped(
              TaskStateBuilder.of(null, null, TaskStatus.DEPLOY_CONFLICT)
                  .repos(List.of(alpha, beta))
                  .build(),
              new DeployStep.Opened(
                  List.of(
                      Deployment.Target.of("alpha", "dev"), Deployment.Target.of("beta", "dev"))),
              1_000);
  private final TaskState betaMerge =
      taskReducer()
          .build()
          .deploys()
          .deployStepped(opened, new DeployStep.Conflicted("beta", Deployment.Cause.MERGE), 1_100);
  private final Answer<ReviewFacts> requestClosed = requestAnswer().build();
  private StateService state;
  private final FakeJobFaults faults = new FakeJobFaults();
  private RequestClosedRead read;

  @BeforeEach
  void readOverStateOnDisk() {
    state = stateService().withRoot(root).build();
    read = new RequestClosedRead(reader, merged, state, faults);
  }

  @Test
  void takesTheConflictedRepositoryOutOfTheTaskWhereTheHostClosedItsRequest() {
    TaskState red =
        taskReducer()
            .build()
            .deploys()
            .deployStepped(
                opened, new DeployStep.Conflicted("beta", Deployment.Cause.RED_PIPELINE), 1_100);
    when(reader.read("ABC-42", "http://mr/beta")).thenReturn(requestClosed);
    when(merged.hostSaidClosed("ABC-42", beta)).thenReturn(true);

    read.read("ABC-42", red);

    verify(merged).hostSaidClosed("ABC-42", beta);
  }

  @Test
  void takesTheRepositoryTheMergeConflictedOnOutOfTheTaskWhereTheHostClosedItsRequest() {
    when(reader.read("ABC-42", "http://mr/beta")).thenReturn(requestClosed);

    read.read("ABC-42", betaMerge);

    verify(merged).hostSaidClosed("ABC-42", beta);
  }

  @Test
  void callsTheRequestOfTheConflictedPrimaryRepositoryGoneOnceAndReadsItNoMore() {
    TaskState red =
        taskReducer()
            .build()
            .deploys()
            .deployStepped(
                opened, new DeployStep.Conflicted("alpha", Deployment.Cause.RED_PIPELINE), 1_100);
    state.putTask("ABC-42", red);
    when(reader.read("ABC-42", "http://mr/alpha")).thenReturn(requestClosed);

    read.read("ABC-42", state.task("ABC-42").orElseThrow());
    read.read("ABC-42", state.task("ABC-42").orElseThrow());

    verify(reader, times(1)).read("ABC-42", "http://mr/alpha");
    assertThat(
            state
                .task("ABC-42")
                .orElseThrow()
                .round()
                .toldOrNone()
                .said(ToldOnce.Kind.REQUEST_GONE, "http://mr/alpha"))
        .isTrue();
  }

  @ParameterizedTest
  @CsvSource({"true,true", "false,false"})
  void saysTheTaskChangedOnlyWhereTheHostClosedTheRequest(boolean closed, boolean changed) {
    when(reader.read("ABC-42", "http://mr/beta"))
        .thenReturn(requestAnswer().withClosed(closed).build());
    when(merged.hostSaidClosed("ABC-42", beta)).thenReturn(true);

    boolean said = read.read("ABC-42", betaMerge);

    assertThat(said).isEqualTo(changed);
  }

  @Test
  void saysNothingChangedWhereTheRequestCouldNotBeRead() {
    when(reader.read("ABC-42", "http://mr/beta")).thenThrow(new PortFailure("down"));

    boolean said = read.read("ABC-42", betaMerge);

    assertThat(said).isFalse();
    assertThat(faults.causes()).containsExactly("down");
  }

  @Test
  void booksNoFailureWhereTheAssistantBreakerIsOpen() {
    when(reader.read("ABC-42", "http://mr/beta")).thenThrow(new AssistantUnavailable("529"));

    boolean said = read.read("ABC-42", betaMerge);

    assertThat(said).isFalse();
    assertThat(faults.causes()).isEmpty();
  }
}
