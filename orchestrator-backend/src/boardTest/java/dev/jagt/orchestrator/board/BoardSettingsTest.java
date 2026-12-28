package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Route;
import dev.jagt.orchestrator.service.StateService;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardSettingsTest extends BoardPageContext {

  @Autowired
  BoardSettingsTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class SettingsDialogLayout {
    @Test
    void theGearOpensTheSettingsPageWithItsFiveSectionsAndNoRoleOrModelSetting() {
      openLiveBoard();

      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();

      assertThat(getPage().locator("#settings-dialog")).isVisible();
      assertThat(getPage().locator("#settings-body section")).hasCount(5);
      assertThat(getPage().locator("#settings-body [role=tab]")).hasCount(5);
      assertThat(getPage().locator("#settings-body section[data-section=projects]")).isVisible();
      assertThat(getPage().locator("#settings-body section[data-section=review]")).isHidden();
      assertThat(getPage().locator("#settings-body [data-key*=model]")).hasCount(0);
      assertThat(getPage().locator("#settings-body [data-key^=agent]")).hasCount(0);
      assertThat(getPage().locator("#settings-body [data-key^='roles.']")).hasCount(1);
    }

    @Test
    void dialogAndSectionTabsKeepTheirBoxWhicheverSectionIsOpen() {
      openLiveBoard();
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();
      assertThat(getPage().locator("#settings-body .tabs")).isVisible();
      String dialogBox =
          "document.querySelector('#settings-dialog').getBoundingClientRect().toJSON()";
      String tabsBox =
          "document.querySelector('#settings-body .tabs').getBoundingClientRect().toJSON()";
      Object dialogOnProjects = getPage().evaluate(dialogBox);
      Object tabsOnProjects = getPage().evaluate(tabsBox);

      getPage().locator("#settings-tab-review").click();

      org.assertj.core.api.Assertions.assertThat(getPage().evaluate(dialogBox))
          .isEqualTo(dialogOnProjects);
      org.assertj.core.api.Assertions.assertThat(getPage().evaluate(tabsBox))
          .isEqualTo(tabsOnProjects);
    }

    @Test
    void longSectionScrollsInsideTheDialogWhileTabsAndCloseStayInView() {
      openLiveBoard();
      getPage().setViewportSize(1000, 360);
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();
      getPage().locator("#settings-tab-review").click();

      getPage()
          .locator("#settings-body section[data-section=review]")
          .evaluate("pane => pane.scrollTo(0, pane.scrollHeight)");

      org.assertj.core.api.Assertions.assertThat(
              getPage()
                  .locator("#settings-body section[data-section=review]")
                  .evaluate("pane => pane.scrollHeight > pane.clientHeight"))
          .isEqualTo(true);
      assertThat(getPage().locator("#settings-tab-review")).isInViewport();
      assertThat(getPage().locator("#close-settings")).isInViewport();
    }

    @Test
    void projectFormButtonsKeepTheDialogPaddingFromBorderAndSeparator() {
      openLiveBoard();
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();
      getPage().locator("#settings-add-project").click();
      assertThat(getPage().locator("#project-dialog")).isVisible();

      Object keepsPadding =
          getPage()
              .evaluate(
                  "(() => {"
                      + "const box = s => document.querySelector(s).getBoundingClientRect();"
                      + "const px = (s, p) =>"
                      + " parseFloat(getComputedStyle(document.querySelector(s))[p]);"
                      + "const head = '#project-dialog .report-head';"
                      + "const separator = box(head).bottom - px(head, 'borderBottomWidth');"
                      + "return ["
                      + "box('#project-dialog').bottom"
                      + " - box('#project-form button[type=submit]').bottom"
                      + " >= px('#project-form', 'paddingBottom'),"
                      + "separator - box('#close-project').bottom >= px(head, 'paddingTop')];})()");

      org.assertj.core.api.Assertions.assertThat(keepsPadding)
          .isEqualTo(java.util.List.of(true, true));
    }

    @Test
    void otherKeysOnTheSectionTabsLeaveTheOpenSectionAsItIs() {
      openLiveBoard();
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();
      getPage().locator("#settings-tab-projects").focus();

      getPage().keyboard().press("ArrowRight");

      assertThat(getPage().locator("#settings-body section[data-section=projects]")).isVisible();
    }

    @Test
    void arrowDownOnTheSectionTabsOpensTheNextSectionAndArrowUpTheOneBefore() {
      openLiveBoard();
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();
      getPage().locator("#settings-tab-projects").focus();

      getPage().keyboard().press("ArrowDown");

      assertThat(getPage().locator("#settings-body section[data-section=projects]")).isHidden();

      getPage().keyboard().press("ArrowUp");

      assertThat(getPage().locator("#settings-body section[data-section=projects]")).isVisible();
    }
  }

  @Nested
  class ProjectForms {
    @Test
    void projectEditButtonNamesItsProject() {
      openLiveBoard();
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();

      assertThat(getPage().locator("#settings-body [data-project=alpha] button"))
          .hasAttribute("aria-label", "Edit alpha");
    }

    @Test
    void projectAddedOnThePageLandsInJagtYmlAndIsListedThere() throws Exception {
      Path folder = Files.createDirectories(BoardRootModel.ROOT.resolve("gamma"));
      new ProcessBuilder("git", "init", "-q", "-b", "main", folder.toString())
          .inheritIO()
          .start()
          .waitFor();
      new ProcessBuilder(
              "git",
              "-C",
              folder.toString(),
              "-c",
              "user.name=t",
              "-c",
              "user.email=t@example.com",
              "commit",
              "-q",
              "--allow-empty",
              "-m",
              "x")
          .inheritIO()
          .start()
          .waitFor();
      openLiveBoard();
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();

      getPage().locator("#settings-add-project").click();
      getPage().locator("#project-path").fill(folder.toString());
      assertThat(getPage().locator("#project-key")).hasValue("gamma");
      getPage().locator("#project-form button[type=submit]").click();

      assertThat(getPage().locator("#settings-body [data-project=gamma]")).isVisible();
      org.assertj.core.api.Assertions.assertThat(
              Files.readString(BoardRootModel.ROOT.resolve("jagt.yml")))
          .contains("    gamma:\n");
    }

    @Test
    void projectEditButtonOpensTheProjectFormFilledWithThatProject() {
      openLiveBoard();
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();

      getPage().locator("#settings-body [data-project=alpha] button").click();

      assertThat(getPage().locator("#project-title")).hasText("Edit alpha");
      assertThat(getPage().locator("#project-key")).hasValue("alpha");
    }
  }

  @Nested
  class SettingsWriteAndRestart {
    @Test
    void changedKeyIsRewrittenWithItsInlineSectionAsBlock() throws Exception {
      openLiveBoard();
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();

      getPage().locator("#settings-tab-review").click();
      getPage().locator("#settings-body [data-key='autoReview.enabled'] input").uncheck();

      assertThat(getPage().locator("#toasts .toast")).containsText("Changed autoReview.enabled");
      org.assertj.core.api.Assertions.assertThat(
              Files.readString(BoardRootModel.ROOT.resolve("jagt.yml")))
          .contains("  autoReview:\n    enabled: false\n");
    }

    @Test
    void keyReadAtStartSaysSoAndOffersTheRestartVerb() {
      openLiveBoard();
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();
      assertThat(getPage().locator("#settings-restart")).isHidden();

      getPage().locator("#settings-tab-review").click();
      getPage().locator("#settings-body [data-key='infraWait.backoff'] input").fill("1m, 2m");
      getPage().locator("#settings-body [data-key='infraWait.backoff'] input").blur();

      assertThat(getPage().locator("#settings-restart")).isVisible();
      assertThat(getPage().locator("#settings-restart-text")).containsText("Pipeline re-run waits");
      com.microsoft.playwright.Request sent =
          getPage()
              .waitForRequest(
                  request -> request.url().endsWith("/api/commands/restart"),
                  () -> getPage().locator("#settings-restart-go").click());
      org.assertj.core.api.Assertions.assertThat(sent.method()).isEqualTo("POST");
    }

    @Test
    void restartFooterAppearingKeepsTheDialogAndFieldsInPlaceAndTheSavedRowReadsSet() {
      openLiveBoard();
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();
      getPage().locator("#settings-tab-review").click();
      String boxes =
          "[...document.querySelectorAll('#settings-dialog, #settings-body [data-key]')]"
              + ".filter(e => e.getClientRects().length)"
              + ".map(e => JSON.stringify(e.getBoundingClientRect()))";
      String field = "#settings-body [data-key='infraWait.backoff'] input";
      getPage().locator(field).focus();
      Object before = getPage().evaluate(boxes);

      getPage().locator(field).fill("1m, 2m");
      getPage().locator(field).blur();

      assertThat(getPage().locator("#settings-restart")).isVisible();
      org.assertj.core.api.Assertions.assertThat(getPage().evaluate(boxes)).isEqualTo(before);
      assertThat(getPage().locator("#settings-body [data-key='infraWait.backoff'] .hint"))
          .hasText("set");
    }

    @Test
    void fileThatCannotBeWrittenIsSaidOnTheBoardAndStaysAsItWas() throws Exception {
      openLiveBoard();
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();
      Path file = BoardRootModel.ROOT.resolve("jagt.yml");
      String before = Files.readString(file);
      file.toFile().setWritable(false);
      try {
        getPage().locator("#settings-tab-review").click();
        getPage().locator("#settings-body [data-key='autoReview.enabled'] input").uncheck();

        assertThat(getPage().locator("#toasts .toast.error")).containsText("not writable");
        org.assertj.core.api.Assertions.assertThat(Files.readString(file)).isEqualTo(before);
      } finally {
        file.toFile().setWritable(true);
      }
    }
  }

  @Nested
  class DefaultsDisplay {
    @Test
    void masterModeShowsTheModeJagtYmlWritesCheckedAndMarkedSet() {
      openLiveBoard();
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();

      getPage().locator("#settings-tab-master").click();

      assertThat(
              getPage().locator("#settings-body [data-key='roles.master.mode'] input[type=radio]"))
          .hasCount(3);
      assertThat(
              getPage().locator("#settings-body [data-key='roles.master.mode'] input[value=act]"))
          .isChecked();
      assertThat(getPage().locator("#settings-body [data-key='roles.master.mode'] .hint"))
          .hasText("set");
    }

    @Test
    @Tag("scenario:board-settings/a-required-choice-is-unset")
    void requiredChoiceIsUnsetShowsNoOptionCheckedAndReadsRequired() {
      openLiveBoard();
      getPage()
          .route(
              "**/api/settings",
              route ->
                  route.fulfill(
                      new Route.FulfillOptions()
                          .setContentType("application/json")
                          .setBody(
                              "[{\"setting\":{\"key\":\"tracker.mode\",\"section\":\"tracker\","
                                  + "\"kind\":\"CHOICE\",\"options\":[\"off\",\"take\"],"
                                  + "\"fallback\":null,\"restart\":false},\"value\":null}]")));
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();

      assertThat(getPage().locator("#settings-body [data-key='tracker.mode'] input:checked"))
          .hasCount(0);
      assertThat(getPage().locator("#settings-body [data-key='tracker.mode'] .hint"))
          .hasText("required");
    }

    @Test
    void unsetFieldShowsTheDefaultTheServerSendsAsPlaceholder() {
      openLiveBoard();
      getPage()
          .route(
              "**/api/settings",
              route ->
                  route.fulfill(
                      new Route.FulfillOptions()
                          .setContentType("application/json")
                          .setBody(
                              "[{\"setting\":{\"key\":\"tracker.assignee\",\"section\":\"tracker\","
                                  + "\"kind\":\"TEXT\",\"options\":[],\"fallback\":\"nobody\","
                                  + "\"restart\":false},\"value\":null}]")));
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();

      assertThat(getPage().locator("#settings-body [data-key='tracker.assignee'] input"))
          .hasAttribute("placeholder", "nobody");
    }

    @Test
    void unsetSwitchWhoseDefaultIsOnShowsOn() {
      openLiveBoard();
      getPage()
          .route(
              "**/api/settings",
              route ->
                  route.fulfill(
                      new Route.FulfillOptions()
                          .setContentType("application/json")
                          .setBody(
                              "[{\"setting\":{\"key\":\"codeReview.postReviewReplies\","
                                  + "\"section\":\"tracker\",\"kind\":\"BOOLEAN\",\"options\":[],"
                                  + "\"fallback\":\"true\",\"restart\":false},\"value\":null}]")));
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();

      assertThat(
              getPage().locator("#settings-body [data-key='codeReview.postReviewReplies'] input"))
          .isChecked();
    }

    @Test
    void listSettingShowsItsItemsCommaSeparatedInOneField() {
      openLiveBoard();
      getPage()
          .route(
              "**/api/settings",
              route ->
                  route.fulfill(
                      new Route.FulfillOptions()
                          .setContentType("application/json")
                          .setBody(
                              "[{\"setting\":{\"key\":\"infraWait.backoff\",\"section\":\"review\","
                                  + "\"kind\":\"LIST\",\"options\":[],\"fallback\":\"1\","
                                  + "\"restart\":true},\"value\":[\"5\",\"15\"]}]")));
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();

      assertThat(getPage().locator("#settings-body [data-key='infraWait.backoff'] input"))
          .hasValue("5, 15");
    }

    @Test
    void namesSettingListsItsNamesAsReadOnlyText() {
      openLiveBoard();
      getPage()
          .route(
              "**/api/settings",
              route ->
                  route.fulfill(
                      new Route.FulfillOptions()
                          .setContentType("application/json")
                          .setBody(
                              "[{\"setting\":{\"key\":\"notifications.channels\","
                                  + "\"section\":\"notifications\",\"kind\":\"NAMES\","
                                  + "\"options\":[],\"fallback\":null,\"restart\":false},"
                                  + "\"value\":[\"desktop\",\"chat\"]}]")));
      getPage().locator("#gear").click();
      getPage().locator("#gear-settings").click();

      assertThat(getPage().locator("#settings-body [data-key='notifications.channels'] .text"))
          .hasText("desktop, chat");
    }
  }
}
