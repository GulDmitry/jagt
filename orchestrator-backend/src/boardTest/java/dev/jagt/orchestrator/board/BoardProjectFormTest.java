package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardProjectFormTest extends BoardPageContext {

  private static final String PUT = "PUT";

  @Autowired
  BoardProjectFormTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void theEnterKeyOpensTheNewTaskFormAtItsTicket() {
    openLiveBoard();

    getPage().keyboard().press("t");

    assertThat(getPage().locator("#launch-dialog")).isVisible();
    assertThat(getPage().locator("#ref")).isFocused();
  }

  @Test
  void addingProjectReadsThePathAndRefusesOneThatIsNotRepository() throws Exception {
    final Path folder = Files.createDirectories(BoardRootModel.ROOT.resolve("notes"));
    final String before = Files.readString(BoardRootModel.ROOT.resolve("jagt.yml"));
    openBoard();
    getPage().locator("#new-task").click();
    getPage().locator("#add-project").click();

    getPage().locator("#project-path").fill(folder.toString());
    assertThat(getPage().locator("#project-checks")).containsText("not a git repository");
    getPage().locator("#project-key").fill("notes");
    getPage().locator("#project-base").fill("origin/main");
    getPage().locator("#project-form button[type=submit]").click();

    assertThat(getPage().locator("#toasts .toast.error")).containsText("not a git repository");
    org.assertj.core.api.Assertions.assertThat(
            Files.readString(BoardRootModel.ROOT.resolve("jagt.yml")))
        .isEqualTo(before);
  }

  @Test
  void commaSeparatedLabelsAndHumanPathsTypedInTheProjectFormAreSentAsLists() throws Exception {
    final Path folder = Files.createDirectories(BoardRootModel.ROOT.resolve("notes"));
    openBoard();
    getPage().locator("#new-task").click();
    getPage().locator("#add-project").click();
    getPage().locator("#project-path").fill(folder.toString());
    getPage().locator("#project-key").fill("notes");
    getPage().locator("#project-base").fill("origin/main");
    getPage().locator("#project-labels").fill("bill, pay");
    getPage().locator("#project-human").fill("**/auth/**");

    com.microsoft.playwright.Request sent =
        getPage()
            .waitForRequest(
                request ->
                    request.url().endsWith("/api/projects") && "POST".equals(request.method()),
                () -> getPage().locator("#project-form button[type=submit]").click());

    org.assertj.core.api.Assertions.assertThat(sent.postData())
        .contains("\"labels\":[\"bill\",\"pay\"]")
        .contains("\"humanPaths\":[\"**/auth/**\"]");
  }

  @Test
  void typingFolderPrefixInTheProjectPathOffersTheFoldersUnderIt() throws Exception {
    Files.createDirectories(BoardRootModel.ROOT.resolve("billing/.git"));
    Files.createDirectories(BoardRootModel.ROOT.resolve("billboard"));
    Files.createDirectories(BoardRootModel.ROOT.resolve("notes"));
    openBoard();
    getPage().locator("#new-task").click();
    getPage().locator("#add-project").click();

    getPage().locator("#project-path").fill(BoardRootModel.ROOT + "/bil");

    assertThat(getPage().locator("#project-folders option")).hasCount(2);
    assertThat(getPage().locator("#project-folders option").first())
        .hasAttribute("value", BoardRootModel.ROOT + "/billing/");
  }

  @Test
  void theProjectVerbTypedAloneOpensTheAddProjectForm() {
    openLiveBoard();

    ask(getPage(), "project");

    assertThat(getPage().locator("#project-dialog")).isVisible();
    assertThat(getPage().locator("#project-path")).isFocused();
  }

  @Test
  void theProjectVerbWithEditAndKeyOpensTheFormFilledWithThatProject() {
    openLiveBoard();

    ask(getPage(), "project edit beta");

    assertThat(getPage().locator("#project-dialog")).isVisible();
    assertThat(getPage().locator("#project-title")).hasText("Edit beta");
    assertThat(getPage().locator("#project-key")).hasValue("beta");
    assertThat(getPage().locator("#project-path"))
        .hasValue(BoardRootModel.ROOT.resolve("beta").toString());
    assertThat(getPage().locator("#project-deploy")).hasValue("dev");
    assertThat(getPage().locator("#project-form button[type=submit]")).hasText("Save to jagt.yml");
  }

  @Test
  void savingAnEditedProjectSendsItsVerifyCommandAsWordsToThatProject() {
    openLiveBoard();
    getPage()
        .route(
            "**/api/projects/beta",
            route -> {
              if (PUT.equals(route.request().method())) {
                route.abort();
              } else {
                route.resume();
              }
            });
    ask(getPage(), "project edit beta");
    assertThat(getPage().locator("#project-key")).hasValue("beta");
    getPage().locator("#project-verify").fill("npm test");

    com.microsoft.playwright.Request sent =
        getPage()
            .waitForRequest(
                request ->
                    request.url().endsWith("/api/projects/beta") && PUT.equals(request.method()),
                () -> getPage().locator("#project-form button[type=submit]").click());

    org.assertj.core.api.Assertions.assertThat(sent.postData())
        .contains("\"verifyCommand\":[\"npm\",\"test\"]");
  }

  @Test
  void anEmptyBoardOffersNewTaskAndProject() {
    openLiveBoard();

    getPage().locator("#empty-project").click();

    assertThat(getPage().locator("#project-dialog")).isVisible();
  }
}
