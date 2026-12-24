package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestReplyDraftBuilder.replyDraft;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardReplyRoundsTest extends BoardPageContext {

  @Autowired
  BoardReplyRoundsTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class DraftBoxes {
    // scenario: board-workspace/reading-the-replies
    @Test
    void theDraftedReviewTabHoldsOneBoxAndOneCheckboxPerPersonBlockAndNoneForReviewerBlocks()
        throws Exception {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-6")
          .withText(
              """
              ## http://mr/1#note_1
              Author: person ana
              > rename
              FIXED - Done.

              ## http://mr/1#note_2
              Author: reviewer
              > leak
              FIXED - Gone.
              """)
          .build();
      putReviewTask("ABC-6");
      openBoard();
      getPage().locator("#tasks .row:has-text(\"a6\") .pick").click();

      getPage().locator("#pane .tabs button[data-tab=round]").click();
      assertThat(getPage().locator("#pane .drafts textarea")).hasCount(1);
      assertThat(getPage().locator("#pane .drafts textarea")).hasValue("Done.");
      assertThat(getPage().locator("#pane .drafts .draft input[type=checkbox]")).hasCount(1);
      assertThat(getPage().locator("#pane .drafts > button")).isDisabled();
      getPage().locator("#pane .drafts .draft input[type=checkbox]").check();
      assertThat(getPage().locator("#pane .drafts > button")).isEnabled();
      getPage().locator("#pane .drafts textarea").fill("");

      assertThat(getPage().locator("#pane .drafts .draft input[type=checkbox]")).hasCount(0);
    }
  }

  @Nested
  class ReplyLineRouting {
    @Test
    void lineSaidAtAnOpenRoundReachesTheSessionOfTheTaskItIsAbout() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-5")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-5");
      when(getTyping().say("a5", "no, answer 1 differently")).thenReturn("Said to the agent.");

      openLiveBoard();
      ask(getPage(), "replies a5");
      getPage().locator("#say").fill("no, answer 1 differently");
      getPage().locator("#say").press("Enter");

      assertThat(getPage().locator("#said")).isVisible();
      verify(getTyping()).say("a5", "no, answer 1 differently");
    }

    @Test
    void theBoardStopsWaitingForTheAnswerAfterFiveMinutesAndSaysNothingCameBack(Page page)
        throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-5")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-5");
      when(getTyping().say("a5", "no, answer 1 differently")).thenReturn("Said to the agent.");
      page.clock().install();
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      ask(page, "replies a5");
      page.locator("#say").fill("no, answer 1 differently");
      page.locator("#say").press("Enter");
      assertThat(page.locator("#said")).isVisible();
      long pausedAt =
          ((Number) Objects.requireNonNull(page.evaluate("Date.now()"))).longValue() + 60_000L;
      page.clock().pauseAt(pausedAt);

      page.clock().runFor(243_000);

      assertThat(page.locator("#said")).isHidden();
      assertThat(page.locator("#toasts .toast")).containsText("nothing said back yet");
    }

    @Test
    void reportThatIsNotAboutOneTaskOffersNoLineEvenWhenAnArgumentNamesOne() {
      getState().putTask("ABC-12", alphaTask("ABC-12", TaskStatus.REVIEW_PENDING).build());

      openLiveBoard();
      ask(getPage(), "activity a12");

      assertThat(getPage().locator("#report-title")).containsText("activity");
      assertThat(getPage().locator("#report-line")).isHidden();
    }

    @Test
    void lineTypedAtOneRoundIsNotCarriedIntoTheNextOneOpened() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-13")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-14")
          .withText("## thread 1\nFIXED - Pinned the count.\n")
          .build();
      putReviewTask("ABC-13");
      getState()
          .putTask(
              "ABC-14",
              alphaTask("ABC-14", TaskStatus.REVIEW_PENDING)
                  .repos(List.of(alphaRepo("ABC-14").withMrUrl("https://host.example/mr/8")))
                  .build());

      openLiveBoard();
      ask(getPage(), "replies a13");
      getPage().locator("#say").fill("no, answer 1 differently");
      getPage().locator("#close-report").click();
      ask(getPage(), "replies a14");

      assertThat(getPage().locator("#say")).hasValue("");
    }

    @Test
    void typedReportNarrowsToTheTaskItNamesInsteadOfAnsweringForAllOfThem() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-2")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.REVIEW_PENDING).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEW_PENDING).build());

      openLiveBoard();
      ask(getPage(), "replies a1");

      assertThat(getPage().locator("#report-body")).containsText("a1 has no drafted replies");
    }

    @Test
    void taskNamedInTheActivityLogOpensFromItsLine() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .standing(sb ->
                      sb.history(List.of(new StatusChange(TaskStatus.IN_PROGRESS, 1_000L, null))))
                  .build());
      getState()
          .putTask(
              "ABC-2",
              alphaTask("ABC-2", TaskStatus.IN_PROGRESS)
                  .standing(sb ->
                      sb.history(List.of(new StatusChange(TaskStatus.IN_PROGRESS, 2_000L, null))))
                  .build());

      openLiveBoard();
      getPage().locator("#reports-toggle").click();
      getPage().locator("#show-activity").click();
      assertThat(getPage().locator("#report-body")).containsText("→ agent working");
      getPage()
          .locator("#report-body a.task-link", new Page.LocatorOptions().setHasText("ABC-2"))
          .click();

      assertThat(getPage().locator("#report")).isHidden();
      assertThat(getPage().locator("#pane article .alias")).hasText("a2");
    }
  }

  @Nested
  class RoundWaitingAndRead {
    @Test
    void whatTheWaitingRingMeansIsReadableOverTheDialogItPulsesIn() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-15")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-15");
      when(getTyping().say("a15", "no, answer 1 differently")).thenReturn("Said to the agent.");

      openLiveBoard();
      ask(getPage(), "replies a15");
      getPage().locator("#say").fill("no, answer 1 differently");
      getPage().locator("#say").press("Enter");
      getPage().locator("#said").hover();

      assertThat(getPage().locator("#report #tip")).isVisible();
    }

    @Test
    void anOpenRoundNobodyHasAnsweredYetShowsNothingWaiting() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-11")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-11");

      openLiveBoard();
      ask(getPage(), "replies a11");

      assertThat(getPage().locator("#said")).isHidden();
    }

    @Test
    void reportAnsweringForEveryTaskHasNoSessionToSayAnythingTo() {
      getState().putTask("ABC-8", alphaTask("ABC-8", TaskStatus.REVIEW_PENDING).build());

      openLiveBoard();
      ask(getPage(), "replies");

      assertThat(getPage().locator("#report")).isVisible();
      assertThat(getPage().locator("#report-line")).isHidden();
    }

    @Test
    void anOpenRoundIsReadAgainWhenTheAgentAnswersUnderIt() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-9")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-9");

      openLiveBoard();
      ask(getPage(), "replies a9");
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-9")
          .withText("## thread 1\nNO CHANGE - The name is the one the caller uses.\n")
          .build();
      getState()
          .putTask(
              "ABC-9",
              getState()
                  .task("ABC-9")
                  .orElseThrow()
                  .withStatus(TaskStatus.REVIEW_PENDING, "answered", getBreakable().nowMillis()));

      assertThat(getPage().locator("#report-body"))
          .containsText("The name is the one the caller uses.");
    }

    @Test
    void roundRewrittenWhileItsReportWasStillBeingReadShowsWhatTheFileSaysNow() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-10")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-10");
      openLiveBoard();
      Path reviewRoot = BoardRootModel.ROOT;
      Runnable rewrite =
          () -> {
            try {
              replyDraft(reviewRoot)
                  .withKey("ABC-10")
                  .withText("## thread 1\nNO CHANGE - The name is the one the caller uses.\n")
                  .build();
            } catch (IOException e) {
              throw new UncheckedIOException("cannot stage the rewrite under " + reviewRoot, e);
            }
          };
      getPage()
          .route(
              "**/api/commands/replies**",
              route -> {
                APIResponse read = route.fetch();
                rewrite.run();
                route.fulfill(new Route.FulfillOptions().setResponse(read));
              });

      ask(getPage(), "replies a10");

      assertThat(getPage().locator("#report-body"))
          .containsText("The name is the one the caller uses.");
    }

    @Test
    void roundReadAgainTwiceShowsTheLaterReadWhenTheEarlierOneAnswersLast() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-19")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-19");
      openLiveBoard();
      ask(getPage(), "replies a19");
      assertThat(getPage().locator("#report-body")).containsText("Renamed it.");
      AtomicReference<Runnable> heldOlderAnswer = new AtomicReference<>();
      Function<Route, String> fetched =
          route -> {
            try (java.io.InputStream in =
                java.net.URI.create(route.request().url()).toURL().openStream()) {
              return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            } catch (IOException e) {
              throw new UncheckedIOException("cannot read " + route.request().url(), e);
            }
          };
      getPage()
          .route(
              "**/api/commands/replies**",
              route -> {
                String read = fetched.apply(route);
                Runnable answer = () -> route.fulfill(new Route.FulfillOptions().setBody(read));
                if (read.contains("The older read.") && heldOlderAnswer.get() == null) {
                  heldOlderAnswer.set(answer);
                } else {
                  answer.run();
                }
              });
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-19")
          .withText("## thread 1\nFIXED - The older read.\n")
          .build();
      getState()
          .putTask(
              "ABC-19",
              getState()
                  .task("ABC-19")
                  .orElseThrow()
                  .withStatus(TaskStatus.REVIEW_PENDING, "older", getBreakable().nowMillis()));
      getPage().waitForCondition(() -> heldOlderAnswer.get() != null);
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-19")
          .withText("## thread 1\nFIXED - The newer read.\n")
          .build();
      getState()
          .putTask(
              "ABC-19",
              getState()
                  .task("ABC-19")
                  .orElseThrow()
                  .withStatus(TaskStatus.REVIEW_PENDING, "newer", getBreakable().nowMillis()));
      assertThat(getPage().locator("#report-body")).containsText("The newer read.");

      getPage().waitForRequestFinished(() -> heldOlderAnswer.get().run());
      getPage().evaluate("() => new Promise(done => requestAnimationFrame(() => done()))");

      org.assertj.core.api.Assertions.assertThat(getPage().locator("#report-body").textContent())
          .contains("The newer read.");
    }
  }
}
