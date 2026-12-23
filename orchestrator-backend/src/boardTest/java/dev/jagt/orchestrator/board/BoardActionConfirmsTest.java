package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestReplyDraftBuilder.replyDraft;
import static org.mockito.Mockito.verifyNoInteractions;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardActionConfirmsTest extends BoardPageContext {

  @Autowired
  BoardActionConfirmsTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void revertingAsksFirstAndSaysOnlyTheLastDeployComesOut() throws Exception {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.DEPLOYED)
                .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                .build());

    openLiveBoard();
    getPage().locator("article details.overflow > summary").click();
    button(getPage(), "Revert").click();
    String asked = DialogsModel.dismissedQuestion(getPage());

    org.assertj.core.api.Assertions.assertThat(asked)
        .startsWith("Revert ABC-1?")
        .contains("This pushes a revert commit to:")
        .contains("alpha → dev")
        .contains("Only the LAST deploy comes out");
    verifyNoInteractions(getCommands());
  }

  @Test
  void closingTaskAsksBeforeAnythingRuns() throws Exception {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

    openLiveBoard();
    button(getPage(), "Done").click();
    String asked = DialogsModel.dismissedQuestion(getPage());

    org.assertj.core.api.Assertions.assertThat(asked).startsWith("Done ABC-1?");
    verifyNoInteractions(getCommands());
  }

  @Test
  void deployingNamesEveryRepositoryAndTheBranchItWouldBePushedTo() throws Exception {
    getState()
        .putTask(
            "ABC-1",
            TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
                .repos(
                    List.of(
                        dev.jagt.orchestrator.task.repo.TaskRepo.of(
                            "alpha", BoardRootModel.ROOT.resolve("ABC-1-alpha").toString()),
                        new dev.jagt.orchestrator.task.repo.TaskRepo(
                            "beta",
                            BoardRootModel.ROOT.resolve("ABC-1-beta").toString(),
                            null,
                            "https://host.example/mr/8")))
                .standing(sb -> sb.lastActiveAt(getBreakable().nowMillis()))
                .ticket(tb -> tb.alias("a1"))
                .build());

    openLiveBoard();
    button(getPage(), "Deploy").click();
    String question = DialogsModel.dismissedQuestion(getPage());

    org.assertj.core.api.Assertions.assertThat(question)
        .startsWith("Deploy ABC-1?")
        .contains("This merges and pushes:")
        .contains("alpha → dev")
        .contains("beta → dev");
    verifyNoInteractions(getCommands());
  }

  @Test
  void deployingAsksAboutTheBranchesAndAdvisesNothingAboutTheRound() throws Exception {
    replyDraft(BoardRootModel.ROOT)
        .withKey("ABC-1")
        .withText("## thread 1\nagreed, fixed\n")
        .build();
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.REVIEW_PENDING)
                .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/9")))
                .standing(sb -> sb.message("widget layout fixed"))
                .build());

    openLiveBoard();
    assertThat(button(getPage(), "Deploy")).isVisible();
    button(getPage(), "Deploy").click();
    String asked = DialogsModel.dismissedQuestion(getPage());

    org.assertj.core.api.Assertions.assertThat(asked)
        .isEqualTo("Deploy ABC-1?\n\nThis merges and pushes:\nalpha → dev");
    verifyNoInteractions(getCommands());
  }
}
