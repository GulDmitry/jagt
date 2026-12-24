package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.plan.PlanBaseline;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardPlanSectionsTest extends BoardPageContext {

  private final PlanBaseline planBaseline;

  @Autowired
  BoardPlanSectionsTest(FakeBreakableJob breakable, StateService state, PlanBaseline planBaseline) {
    super(breakable, state);
    this.planBaseline = planBaseline;
  }

  @Test
  @Tag("scenario:board-diff/a-plan-written-then-opened")
  void theArtifactsTabShowsPlanSectionCollapsedUntilItsSummaryIsPressedFromTheKeyboard()
      throws Exception {
    Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-8-alpha"));
    Files.writeString(
        worktree.resolve("plan.md"),
        "# The plan\n\n<details>\n<summary>Files</summary>\n\n- Status.java\n\n</details>\n");
    getState().putTask("ABC-8", alphaTask("ABC-8", TaskStatus.PLAN_PENDING).build());
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=artifacts]").click();

    assertThat(getPage().locator("#pane .doc details > summary")).hasText("Files");
    assertThat(getPage().locator("#pane .doc details li")).isHidden();
    getPage().locator("#pane .doc details > summary").focus();
    getPage().keyboard().press("Enter");
    assertThat(getPage().locator("#pane .doc details li")).isVisible();
  }

  @Test
  @Tag("scenario:board-diff/a-line-changed-inside-a-collapsed-section")
  void theArtifactsTabMarksTheSummaryOfCollapsedSectionHoldingLineChangedSinceApproval()
      throws Exception {
    Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-9-alpha"));
    getState().putTask("ABC-9", alphaTask("ABC-9", TaskStatus.PLAN_PENDING).build());
    Files.writeString(
        worktree.resolve("plan.md"),
        "# The plan\n\n<details>\n<summary>Files</summary>\n\n- Status.java\n\n</details>\n");
    planBaseline.keep("ABC-9");
    Files.writeString(
        worktree.resolve("plan.md"),
        "# The plan\n\n<details>\n<summary>Files</summary>\n\n- Fee.java\n\n</details>\n");
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=artifacts]").click();

    assertThat(getPage().locator("#pane .doc details > summary.changed")).hasText("Files");
    assertThat(getPage().locator("#pane .doc details li")).isHidden();
  }
}
