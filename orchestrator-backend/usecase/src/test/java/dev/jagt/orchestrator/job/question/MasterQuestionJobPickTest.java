package dev.jagt.orchestrator.job.question;

import static dev.jagt.orchestrator.job.TestMasterAnswerTaskBuilder.askingTask;
import static dev.jagt.orchestrator.job.question.TestMasterQuestionJobBuilder.masterQuestionJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.verdict.Acted;
import dev.jagt.orchestrator.job.verdict.MasterAnswers;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterQuestionJobPickTest {

  @TempDir private Path root;

  private StateService state;
  private PanelAnswer panel;
  private MasterAnswers answers;
  private MasterQuestionJob job;

  @BeforeEach
  void setUp() {
    state = stateService().withRoot(root).build();
    panel = mock(PanelAnswer.class);
    answers = mock(MasterAnswers.class);
    job = masterQuestionJob().build(state, panel, answers);
  }

  @Test
  void answersTheAskingTaskBehindTaskThatIsNotAsking() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    state.putTask("ABC-2", askingTask().build());
    when(panel.answer(eq("ABC-2"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelDecision("keep v2 beside v3", "", Press.NONE));
    when(answers.decided(anyString(), any(), anyString(), any(), any(), any()))
        .thenReturn(new Acted(true, new Writing.Written()));

    job.run();

    verify(panel).answer(eq("ABC-2"), any(), eq("keep v2?"), any(), anyBoolean());
  }

  @Test
  void logsTheRunawayAtWarnAsUnowned() {
    TaskState asking =
        askingTask().withStatus(TaskStatus.REVIEW_PENDING).withMessage("override?").build();
    state.putTask("ABC-1", asking);
    when(answers.answersOverThisTree(asking)).thenReturn(9);

    try (FakeLogCapture log = new FakeLogCapture(MasterQuestionReplies.class)) {
      job.run();

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel().toString()).isEqualTo("WARN");
            assertThat(event.getFormattedMessage()).isEqualTo("master answer unowned");
            assertThat(event.getKeyValuePairs().toString())
                .contains("answers over a tree nothing changed in");
          });
    }
  }

  @Test
  void logsTheQuestionTheHumanKeptAsWithheldAtInfo() {
    state.putTask(
        "ABC-1",
        askingTask().withMessage("needs the registry").withRepoRequest("registry").build());
    job = masterQuestionJob().withMine(List.of("repo")).build(state, panel, answers);

    try (FakeLogCapture log = new FakeLogCapture(MasterQuestionReplies.class)) {
      job.run();

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel().toString()).isEqualTo("INFO");
            assertThat(event.getFormattedMessage()).isEqualTo("master answer withheld");
          });
    }
  }
}
