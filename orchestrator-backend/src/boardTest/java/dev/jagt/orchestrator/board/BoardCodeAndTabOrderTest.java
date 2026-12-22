package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.assertions.LocatorAssertions;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardCodeAndTabOrderTest extends BoardPageContext {

  @Autowired
  BoardCodeAndTabOrderTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void theOpenTaskTabsStandInTheOrderTheyAreUsed() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openBoard();

    assertThat(getPage().locator("#pane .tabs button"))
        .hasText(
            new String[] {"Overview", "Drafted review", "Artifacts", "Code", "Diff", "Session"});
  }

  @Test
  void theOpenTaskViewsReadAsOneRowOfTabsWithTheSelectedOneMarked() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openBoard();

    assertThat(getPage().locator("#pane .tabs")).hasCSS("flex-direction", "row");
    assertThat(getPage().locator("#pane .tabs button[aria-selected=true]")).hasCount(1);
    assertThat(getPage().locator("#pane .tabs button[aria-selected=true]"))
        .hasCSS("border-bottom-width", "2px");
  }

  @Test
  void codeTabShowsOneFileOfTheWorktreeHighlighted() throws Exception {
    Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-6-alpha"));
    Files.writeString(worktree.resolve("A.java"), "public class A {}\n");
    new ProcessBuilder("git", "init", "-q").directory(worktree.toFile()).start().waitFor();
    getState().putTask("ABC-6", alphaTask("ABC-6", TaskStatus.IN_PROGRESS).build());
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=code]").click();

    assertThat(getPage().locator("#pane .code-view .cm-content")).containsText("public class A");
    assertThat(getPage().locator("#pane .code-view .tok-keyword").first()).isVisible();
  }

  @Test
  void codeTabListsTheChangedFilesWithCountsAndOpensOneBesideItsSource(Page page) throws Exception {
    Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-1-alpha"));
    Files.writeString(worktree.resolve("A.java"), "keep\nnew\nkeep\n");
    Files.writeString(worktree.resolve("B.java"), "one\ntwo\n");
    new ProcessBuilder("git", "init", "-q").directory(worktree.toFile()).start().waitFor();
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    page.route(
        "**/api/tasks/diff*",
        route ->
            route.fulfill(
                new com.microsoft.playwright.Route.FulfillOptions()
                    .setContentType("application/json")
                    .setBody(
                        "[{\"project\":\"alpha\",\"base\":\"origin/main\",\"cut\":false,\"diff\":"
                            + "\"diff --git a/A.java b/A.java\\n--- a/A.java\\n+++ b/A.java\\n"
                            + "@@ -1,3 +1,3 @@\\n keep\\n-old\\n+new\\n keep\\n"
                            + "diff --git a/B.java b/B.java\\n--- a/B.java\\n+++ b/B.java\\n"
                            + "@@ -1,0 +1,2 @@\\n+one\\n+two\\n\"}]")));
    page.navigate("http://localhost:" + getPort() + "/");
    page.locator("#pane .tabs button[data-tab=code]").click();

    page.locator("#pane .code-modes button", new Page.LocatorOptions().setHasText("Changes"))
        .click();

    assertThat(page.locator("#pane .code-change"))
        .hasText(new String[] {"A.java +1 −1", "B.java +2 −0"});
    page.locator("#pane .code-change").first().click();
    assertThat(page.locator("#pane .code-view .cm-mergeView"))
        .isVisible(new LocatorAssertions.IsVisibleOptions().setTimeout(20_000));
    assertThat(page.locator("#pane .code-view .cm-mergeView .cm-content").first())
        .containsText("old");
    assertThat(page.locator("#pane .code-view .cm-mergeView .cm-content").last())
        .containsText("new");
  }

  @Test
  void cardOffersNoCodeOrDiffButtonWhileKeysSelectTheirTabs() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openBoard();

    assertThat(getPage().locator("#pane button[data-action=code]")).hasCount(0);
    assertThat(getPage().locator("#pane button[data-action=diff]")).hasCount(0);

    getPage().keyboard().press("o");
    assertThat(getPage().locator("#pane .tabs button[data-tab=code]"))
        .hasAttribute("aria-selected", "true");

    getPage().keyboard().press("g");
    assertThat(getPage().locator("#pane .tabs button[data-tab=diff]"))
        .hasAttribute("aria-selected", "true");
  }

  @Test
  void codeTabNamesTheCauseWhenTheViewerDoesNotLoad(Page page) {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    page.route("**/viewer/Code.js", Route::abort);
    page.navigate("http://localhost:" + getPort() + "/");

    page.locator("#pane .tabs button[data-tab=code]").click();

    assertThat(page.locator("#pane .detail.problem")).containsText("could not read it");
    assertThat(page.locator("#pane .muted", new Page.LocatorOptions().setHasText("reading")))
        .hasCount(0);
  }

  @Test
  void codeTabNamesTheCauseWhenTheTreeCannotBeRead(Page page) {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    page.route(
        "**/api/tasks/code/tree*",
        route ->
            route.fulfill(
                new com.microsoft.playwright.Route.FulfillOptions()
                    .setStatus(400)
                    .setContentType("application/json")
                    .setBody("{\"error\":\"the worktree of alpha is not on disk\"}")));
    page.navigate("http://localhost:" + getPort() + "/");

    page.locator("#pane .tabs button[data-tab=code]").click();

    assertThat(page.locator("#pane .code .detail.problem"))
        .hasText("the worktree of alpha is not on disk");
    assertThat(page.locator("#pane .code .muted", new Page.LocatorOptions().setHasText("reading")))
        .hasCount(0);
  }

  @Test
  void theDiffTabMarksAddedAndRemovedLinesAndSaysWhenItWasCut(Page page) {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    page.route(
        "**/api/tasks/diff*",
        route ->
            route.fulfill(
                new com.microsoft.playwright.Route.FulfillOptions()
                    .setContentType("application/json")
                    .setBody(
                        "[{\"project\":\"alpha\",\"base\":\"origin/main\",\"cut\":true,\"diff\":"
                            + "\"--- a/f\\n+++ b/f\\n@@ -1 +1 @@\\n-old\\n+new\\n\"}]")));
    page.navigate("http://localhost:" + getPort() + "/");

    page.locator("#pane .tabs button[data-tab=diff]").click();

    assertThat(page.locator("#pane .diff h2")).hasText("alpha · origin/main");
    assertThat(page.locator("#pane .diff .changed")).hasText("+new\n");
    assertThat(page.locator("#pane .diff .removed")).hasText("-old\n");
    assertThat(page.locator("#pane .diff p.muted"))
        .hasText("The diff is cut here; the rest is not shown.");
  }

  @Test
  void typedCodeVerbOpensTheCodeTabWhenItsToastSaysTheEditorOpened() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getCommands().press("ABC-1", TaskAction.CODE, null))
        .thenReturn(new Pressed("Opened ABC-1 in the editor.", Outcome.Kind.OK));
    openLiveBoard();

    ask(getPage(), "code a1");

    assertThat(getPage().locator("#pane .tabs button[data-tab=code]"))
        .hasAttribute("aria-selected", "true");
  }
}
