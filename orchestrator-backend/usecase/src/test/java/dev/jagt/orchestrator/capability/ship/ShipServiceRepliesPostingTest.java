package dev.jagt.orchestrator.capability.ship;

import static dev.jagt.orchestrator.testing.TestUnreadBuilder.unread;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.config.review.CodeReviewConfig;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShipServiceRepliesPostingTest {

  @TempDir private Path root;
  private ShipWorldModel world;

  @BeforeEach
  void oneProjectAndTasksAddressedByTheirId() {
    world = ShipWorldModel.of(root);
  }

  @Test
  void saysTheRepliesAreTheHumansToPostWherePostingWasTurnedOff() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build());
    when(world.config().load())
        .thenReturn(
            ShipWorldModel.configured()
                .withCodeReview(CodeReviewConfig.defaults().withPostReviewReplies(false)));

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.message())
        .contains("review_replies.md is yours to post (postReviewReplies=false)");
  }

  @Test
  void postsAnUnknownBlockAsTheKindTheHostNowNamesWhenTheShipRuns() throws Exception {
    Path replies = root.resolve("review_replies.md");
    Files.writeString(replies, "## http://mr/2#note_9\nAuthor: unknown coderabbitai\n\nDone.\n");
    world.tasks().holdsTwoRequestsFrom(root);
    when(world.notes().notes(anyString(), eq("http://mr/1")))
        .thenReturn(Billed.read(List.of(), TokenUsage.NONE));
    when(world.notes().notes(anyString(), eq("http://mr/2")))
        .thenReturn(
            Billed.read(
                List.of(RequestNote.defaults().withAuthor("coderabbitai").withKind(AuthorKind.BOT)),
                TokenUsage.NONE));

    world.ships().ship("ABC-42");

    assertThat(replies).content().contains("Author: bot coderabbitai").doesNotContain("unknown");
  }

  @Test
  void leavesAnUnknownBlockUnknownWhenTheHostCannotBeRead() throws Exception {
    Path replies = root.resolve("review_replies.md");
    String drafted = "## http://mr/2#note_9\nAuthor: unknown coderabbitai\n\nDone.\n";
    Files.writeString(replies, drafted);
    world.tasks().holdsTwoRequestsFrom(root);
    when(world.notes().notes(anyString(), anyString()))
        .thenReturn(unread().withFailure("rate limit exceeded").build());

    world.ships().ship("ABC-42");

    assertThat(replies).content().isEqualTo(drafted);
  }

  @Nested
  class MasterShip {

    @BeforeEach
    void reviewPendingTaskUnderActingMaster() {
      world
          .state()
          .putTask(
              "ABC-42",
              TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                  .ticket(tb -> tb.title("t"))
                  .build());
      when(world.config().load())
          .thenReturn(
              ShipWorldModel.configured()
                  .withArbiter(
                      ArbiterConfig.defaults()
                          .withMode("act")
                          .withMine(List.of("scope", "plan", "replan", "deploy", "revert"))));
    }

    @Test
    void forbidsTheRepliesOfMasterShipWhereNoMasterCaseAllowsTheReply() {
      OriginContext.as(ActionOrigin.MASTER, () -> world.ships().ship("ABC-42"));

      verify(world.relay())
          .write(
              eq("ABC-42"),
              eq(Step.SHIP),
              contains("this ship is the Master session's"),
              any(SessionStanding.class));
    }

    @Test
    void leavesTheRepliesOfMasterShipToTheSessionWhereMasterCaseAllowsThem() throws Exception {
      Files.createDirectories(root.resolve("roles/master"));
      Files.writeString(
          root.resolve("roles/master/cases.md"),
          """
          ## reply

          move: reply
          at: REVIEW_PENDING
          by: master
          The Master lets the session reply.
          """);

      OriginContext.as(ActionOrigin.MASTER, () -> world.ships().ship("ABC-42"));

      verify(world.relay())
          .write(
              eq("ABC-42"),
              eq(Step.SHIP),
              contains("post each drafted reply"),
              any(SessionStanding.class));
    }
  }
}
