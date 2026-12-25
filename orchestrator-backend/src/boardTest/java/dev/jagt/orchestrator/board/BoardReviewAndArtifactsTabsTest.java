package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestReplyDraftBuilder.replyDraft;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Page;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.plan.PlanBaseline;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.launch.Launched;
import dev.jagt.orchestrator.task.master.Master;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardReviewAndArtifactsTabsTest extends BoardPageContext {

  private final PlanBaseline planBaseline;

  @Autowired
  BoardReviewAndArtifactsTabsTest(
      FakeBreakableJob breakable, StateService state, PlanBaseline planBaseline) {
    super(breakable, state);
    this.planBaseline = planBaseline;
  }

  @Test
  void theReviewRoundTabReadsTheDraftedRepliesOrSaysThereAreNone() throws Exception {
    replyDraft(BoardRootModel.ROOT)
        .withKey("ABC-2")
        .withText("## thread 1\nFIXED - Renamed it.\n")
        .build();
    putReviewTask("ABC-2");
    getState().putTask("ABC-3", alphaTask("ABC-3", TaskStatus.IN_PROGRESS).build());
    openBoard();
    getPage().locator("#tasks .row:has-text(\"a2\") .pick").click();

    getPage().locator("#pane .tabs button[data-tab=round]").click();
    assertThat(getPage().locator("#pane .round")).containsText("Renamed it.");
    assertThat(getPage().locator("#pane .round .verdict.ok")).hasText("FIXED");
    getPage().locator("#tasks .row:has-text(\"a3\") .pick").click();

    assertThat(getPage().locator("#pane .round"))
        .containsText("Nothing is drafted for this round.");
  }

  @Test
  void theDraftedReviewTabIsMarkedUntilOpenedAndAgainWhenTheRepliesAreWrittenAnew()
      throws Exception {
    Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-5-alpha"));
    Path replies = worktree.resolve("review_replies.md");
    Files.writeString(replies, "## thread 1\nFIXED - Renamed it.\n");
    putReviewTask("ABC-5");
    openBoard();
    assertThat(getPage().locator("#pane .tabs button[data-tab=round] .badge.required"))
        .hasText("new");

    getPage().locator("#pane .tabs button[data-tab=round]").click();
    getPage().locator("#pane .tabs button[data-tab=overview]").click();
    assertThat(getPage().locator("#pane .tabs button[data-tab=round] .badge")).hasCount(0);
    Files.writeString(replies, "## thread 1\nFIXED - Renamed it again.\n");
    Files.setLastModifiedTime(
        replies, java.nio.file.attribute.FileTime.fromMillis(getBreakable().nowMillis() + 60_000));
    getState()
        .putTask(
            "ABC-5",
            getState()
                .task("ABC-5")
                .orElseThrow()
                .withStatus(
                    TaskStatus.REVIEW_PENDING, "answered again", getBreakable().nowMillis()));

    assertThat(getPage().locator("#pane .tabs button[data-tab=round] .badge.required"))
        .hasText("new");
  }

  @Test
  void theArtifactsTabListsTheDocumentsThePresentWorktreeHoldsAndShowsTheOnePickedRendered()
      throws Exception {
    Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-4-alpha"));
    Files.writeString(worktree.resolve("plan.md"), "# The plan\n");
    Files.writeString(
        worktree.resolve("task_visual.md"), "# The sketch\n\n| a | b |\n|---|---|\n| 1 | 2 |\n");
    getState().putTask("ABC-4", alphaTask("ABC-4", TaskStatus.IN_PROGRESS).build());
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=artifacts]").click();
    assertThat(getPage().locator("#pane .doc-names button[data-file=\"task_notes.md\"]"))
        .hasCount(0);
    assertThat(getPage().locator("#pane .doc h1")).hasText("The plan");
    getPage().locator("#pane .doc-names button[data-file=task_visual\\.md]").click();

    assertThat(getPage().locator("#pane .doc h1")).hasText("The sketch");
    assertThat(getPage().locator("#pane .doc table td").first()).hasText("1");
  }

  @Test
  void theArtifactsTabMarksPlanLineChangedSinceItsApprovalAndStrikesOneRemoved() throws Exception {
    Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-7-alpha"));
    getState().putTask("ABC-7", alphaTask("ABC-7", TaskStatus.PLAN_PENDING).build());
    Files.writeString(
        worktree.resolve("plan.md"), "# The plan\n\nRetry the upload once\n\nShip it\n");
    planBaseline.keep("ABC-7");
    Files.writeString(
        worktree.resolve("plan.md"),
        "# The plan\n\nRetry the upload twice\n\nShip it\n\nAnnounce it\n");
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=artifacts]").click();

    assertThat(getPage().locator("#pane .doc .changed"))
        .hasText(new String[] {"Retry the upload twice", "Announce it"});
    assertThat(getPage().locator("#pane .doc .removed")).hasText("Retry the upload once");
    assertThat(getPage().locator("#pane .doc .removed"))
        .hasCSS("text-decoration-line", "line-through");
    assertThat(getPage().locator("#pane .doc p:not(.changed):not(.removed)")).hasText("Ship it");
  }

  @Test
  void mermaidFenceInAnOpenDocumentIsDrawnAsDiagram() throws Exception {
    Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-5-alpha"));
    Files.writeString(
        worktree.resolve("task_visual.md"), "```mermaid\nsequenceDiagram\nA->>B: go\n```\n");
    getState().putTask("ABC-5", alphaTask("ABC-5", TaskStatus.IN_PROGRESS).build());
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=artifacts]").click();

    assertThat(getPage().locator("#pane .doc .mermaid svg")).isVisible();
  }

  @Test
  void mermaidFenceThatCannotBeParsedReportsTheFailureInAnErrorToast() throws Exception {
    Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-7-alpha"));
    Files.writeString(worktree.resolve("task_visual.md"), "```mermaid\nnot a diagram\n```\n");
    getState().putTask("ABC-7", alphaTask("ABC-7", TaskStatus.IN_PROGRESS).build());
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=artifacts]").click();

    assertThat(getPage().locator("#toasts .toast.error"))
        .containsText("could not draw the diagram");
  }

  @Test
  void mermaidFailureThatIsNotAnErrorIsReportedByItsValue(Page page) throws Exception {
    Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-8-alpha"));
    Files.writeString(worktree.resolve("task_visual.md"), "```mermaid\ngraph TD\n```\n");
    getState().putTask("ABC-8", alphaTask("ABC-8", TaskStatus.IN_PROGRESS).build());
    page.route(
        "**/vendor/mermaid.min.js",
        route ->
            route.fulfill(
                new com.microsoft.playwright.Route.FulfillOptions()
                    .setContentType("text/javascript")
                    .setBody(
                        "globalThis.mermaid = { initialize() {},"
                            + " run() { return Promise.reject('renderer gone'); } };")));
    page.navigate("http://localhost:" + getPort() + "/");

    page.locator("#pane .tabs button[data-tab=artifacts]").click();

    assertThat(page.locator("#toasts .toast.error"))
        .containsText("could not draw the diagram: renderer gone");
  }

  @Test
  void theRoundTabReadsRepliesThatAppearedWithoutAnyPush() throws Exception {
    Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-4-alpha"));
    putReviewTask("ABC-4");
    when(getLauncher().launch(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9."));
    openBoard();
    getPage().locator("#pane .tabs button[data-tab=round]").click();
    assertThat(getPage().locator("#pane .round"))
        .containsText("Nothing is drafted for this round.");

    replyDraft(BoardRootModel.ROOT)
        .withKey("ABC-4")
        .withText("## thread 1\nFIXED - Renamed it.\n")
        .build();
    getPage().locator("#new-task").click();
    getPage().locator("#ref").fill("ABC-9");
    getPage().locator("#project input[value=alpha]").check();
    getPage().locator("#launch button[type=submit]").click();

    assertThat(getPage().locator("#pane .round")).containsText("Renamed it.");
  }

  @Test
  void theArtifactsTabSaysWhatTheSessionJudgedOnEachSwitch() {
    getState()
        .putTask(
            "ABC-6",
            alphaTask("ABC-6", TaskStatus.IN_PROGRESS)
                .gate(gb -> gb.switches(java.util.Map.of("visualize", "no — config-only change")))
                .build());
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=artifacts]").click();

    assertThat(getPage().locator("#pane .artifacts .switches"))
        .hasText("visualize: no — config-only change");
  }

  @Test
  void clickingTheMarkOfOneTaskWaitingForItsPlanOpensThePlanInTheArtifactsTab() throws Exception {
    Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-8-alpha"));
    Files.writeString(worktree.resolve("plan.md"), "# The plan\n");
    getState()
        .putTask(
            "ABC-8",
            alphaTask("ABC-8", TaskStatus.PLAN_PENDING)
                .work(wb -> wb.master(Master.defaults().withLeft("approve the plan")))
                .build());
    getState().putTask("ABC-9", alphaTask("ABC-9", TaskStatus.REVIEWED).build());
    openBoard();

    getPage().locator("button.badge[data-file=plan\\.md]").click();

    assertThat(getPage().locator("#pane .tabs button[data-tab=artifacts]"))
        .hasAttribute("aria-selected", "true");
    assertThat(getPage().locator("#pane .doc h1")).hasText("The plan");
    assertThat(getPage().locator("button.pick[data-select=ABC-9] .badge:not([data-file])"))
        .hasCount(1);
  }
}
