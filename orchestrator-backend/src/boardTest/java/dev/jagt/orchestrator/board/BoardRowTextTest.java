package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardRowTextTest extends BoardPageContext {

  private final JobScheduler jobs;

  @Autowired
  BoardRowTextTest(FakeBreakableJob breakable, StateService state, JobScheduler jobs) {
    super(breakable, state);
    this.jobs = jobs;
  }

  @Nested
  class RequestAndPollText {
    @Test
    void pollRunningAsItShouldIsNotNewsWhileItsNextLookStaysOnTheRequest() {
      long shipped = getBreakable().nowMillis();
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(
                      List.of(
                          alphaRepo("ABC-1").withMrUrl("https://host/alpha/-/merge_requests/1")))
                  .standing(sb -> sb.lastActiveAt(shipped))
                  .round(rb -> rb.mrCreatedAt(shipped).lastPolledAt(shipped))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("#auto-review")).isHidden();
      assertThat(getPage().locator("article .meta a.mr-age"))
          .hasAttribute("data-tip", Pattern.compile("next poll 10m"));
    }

    @Test
    void theRequestSaysHowOftenItsTaskWasShipped() {
      long now = getBreakable().nowMillis();
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(
                      List.of(
                          alphaRepo("ABC-1").withMrUrl("https://host/alpha/-/merge_requests/1")))
                  .standing(sb ->
                      sb.lastActiveAt(now)
                          .history(
                              List.of(
                                  new StatusChange(TaskStatus.SHIPPING, now - 3000, null),
                                  new StatusChange(TaskStatus.IN_PROGRESS, now - 2000, null),
                                  new StatusChange(TaskStatus.SHIPPING, now - 1000, null))))
                  .round(rb -> rb.mrCreatedAt(now))
                  .build());

      openBoard();

      assertThat(getPage().locator("article .meta a.mr-age"))
          .hasAttribute("data-tip", Pattern.compile("shipped 2 times"));
    }

    @Test
    void saysNothingAboutPollForTaskThatIsNotOutForReview() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();

      assertThat(getPage().locator("article")).hasCount(1);
      assertThat(getPage().locator("article a.mr-age")).hasCount(0);
    }
  }

  @Nested
  class RowTitleFit {
    @Test
    void theOpenTaskShowsTitleTooLongForItsRowWhole() {
      String whole = "A ticket whose first paragraph was pasted into its title".repeat(4);
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS).ticket(tb -> tb.title(whole)).build());

      openLiveBoard();

      assertThat(getPage().locator("#pane article .title")).hasText(whole);
      assertThat(getPage().locator("#tasks .row-title")).hasText(whole);
    }

    @Test
    void rowTitleTooLongForItsRowShowsWholeOnHover() {
      String whole = "A ticket whose first paragraph was pasted into its title".repeat(4);
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS).ticket(tb -> tb.title(whole)).build());
      openBoard();

      getPage().locator("#tasks .row-title").hover();

      assertThat(getPage().locator("#tip")).hasText(whole);
    }

    @Test
    void rowBadgeEndsInEllipsisBeforeRowTitleDoes() {
      TaskStop stop =
          new TaskStop(
              TaskStop.Trigger.SHIPS, 1_700_000_000_000L, "a ship asked past 3 without a new note");
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.title("Refund webhook retries"))
                  .work(wb -> wb.stop(stop).master(Master.defaults().withAskedStop(stop.key())))
                  .build());
      openBoard();

      Object badgeClipped =
          getPage()
              .locator("#tasks .row-line .badge")
              .evaluate("e => e.scrollWidth > e.clientWidth");
      Object titleClipped =
          getPage().locator("#tasks .row-title").evaluate("e => e.scrollWidth > e.clientWidth");

      org.assertj.core.api.Assertions.assertThat(badgeClipped).isEqualTo(true);
      org.assertj.core.api.Assertions.assertThat(titleClipped).isEqualTo(false);
    }

    @Test
    void rowTitleThatFitsItsRowShowsNoHover() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS).ticket(tb -> tb.title("Short")).build());
      openBoard();

      getPage().locator("#tasks .row-title").hover();

      assertThat(getPage().locator("#tip")).isHidden();
    }

    @Test
    void theOpenTaskShowsItsWholeLine() {
      String reason = "a merge conflict in a file whose path runs on ".repeat(4);
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.DEPLOY_CONFLICT)
                  .standing(sb -> sb.message(reason))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("#pane article .detail")).hasText("NEEDS YOU: " + reason);
    }
  }

  @Nested
  class ChipDrawing {
    @Test
    void drawsTheBoardTheHumanStoppedAsDashedPausedChip() throws Exception {
      Files.writeString(
          BoardRootModel.ROOT.resolve("board-stopped"), Long.toString(getBreakable().nowMillis()));

      openBoard();

      assertThat(getPage().locator("#role-chips button.chip.paused")).hasText("‖ board stopped");
    }

    @Test
    void drawsActJagtDroppedAsStalledChip() throws Exception {
      Files.createDirectories(BoardRootModel.ROOT.resolve("roles/master"));
      Files.writeString(BoardRootModel.ROOT.resolve("roles/master/brief.md"), "brief");
      Files.writeString(BoardRootModel.ROOT.resolve("act-stopped"), "ABC-1\n");

      openBoard();

      assertThat(getPage().locator("#role-chips button.chip.stalled")).hasText("■ act stopped");
    }

    @Test
    void drawsStartCutShortAsBadChip() throws Exception {
      Files.writeString(
          BoardRootModel.ROOT.resolve("pending-starts.json"),
          "[{\"key\":\"ABC-42\",\"request\":{\"ref\":\"ABC-42\"},\"startedAt\":1000,"
              + "\"placement\":\"PLACED\"}]");

      openBoard();

      assertThat(getPage().locator("#role-chips button.chip.bad")).hasText("start interrupted");
    }

    @Test
    void pressingTheStartCutShortChipOpensItsDetailAsTextThatCopiesWhole() throws Exception {
      Files.writeString(
          BoardRootModel.ROOT.resolve("pending-starts.json"),
          "[{\"key\":\"ABC-42\",\"request\":{\"ref\":\"ABC-42\"},\"startedAt\":1000,"
              + "\"placement\":\"PLACED\"}]");
      openBoard();

      getPage().locator("#role-chips .chip.bad").click();
      getPage().mouse().move(5, 5);
      getPage().mouse().move(300, 300);
      getPage().locator("#report-body").selectText();
      String copied = (String) getPage().evaluate("() => getSelection().toString()");

      assertThat(getPage().locator("#report")).isVisible();
      org.assertj.core.api.Assertions.assertThat(copied).contains("ABC-42: ABC-42");
    }

    @Test
    void anOpenTipOnTheJobsChipFollowsItsCountdownThroughRepaint(Page page) {
      getBreakable().breakIt();
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      jobs.runNow("breakable");
      page.waitForCondition(() -> !jobs.summary(getBreakable().nowMillis()).failing().isEmpty());
      page.waitForCondition(() ->
          Objects.requireNonNull(jobs.summary(getBreakable().nowMillis()).nextRunAt())
              > getBreakable().nowMillis());
      long now = getBreakable().nowMillis();
      long nextRunAt = Objects.requireNonNull(jobs.summary(now).nextRunAt());
      getPages().setClockTime(nextRunAt - Duration.ofMinutes(11).toMillis());
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.lastActiveAt(now))
                  .build());
      page.locator("#jobs-pulse").hover();
      assertThat(page.locator("#tip")).containsText("next run: 11m");

      getPages().setClockTime(nextRunAt - Duration.ofMinutes(6).toMillis());
      getState()
          .putTask(
              "ABC-2",
              alphaTask("ABC-2", TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.lastActiveAt(now))
                  .build());

      assertThat(page.locator("#tasks .row")).hasCount(2);
      assertThat(page.locator("#tip")).containsText("next run: 6m");
    }

    @Test
    void theJobsChipHoverNamesTheFailingJobAndItsCause() {
      getBreakable().breakIt();
      openBoard();
      jobs.runNow("breakable");
      getPage()
          .waitForCondition(() -> !jobs.summary(getBreakable().nowMillis()).failing().isEmpty());
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      getPage().locator("#jobs-pulse").hover();

      assertThat(getPage().locator("#tip"))
          .containsText("breakable: java.lang.IllegalStateException: job broken");
    }
  }
}
