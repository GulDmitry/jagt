package dev.jagt.orchestrator.capability.ship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShipServiceRepliesPostingTest {

  @TempDir private Path root;
  private FakeShipWorld world;

  @BeforeEach
  void oneProjectAndTasksAddressedByTheirId() {
    world = FakeShipWorld.of(root);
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
            FakeShipWorld.configured()
                .withCodeReview(
                    ConfigFile.CodeReviewConfig.defaults().withPostReviewReplies(false)));

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.message())
        .contains("review_replies.md is yours to post (postReviewReplies=false)");
  }

  @Test
  void postsAnUnknownBlockAsTheKindTheHostNowNamesWhenTheShipRuns() throws Exception {
    Path replies = root.resolve("review_replies.md");
    Files.writeString(replies, "## http://mr/2#note_9\nAuthor: unknown coderabbitai\n\nDone.\n");
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", root.toString(), TaskStatus.REVIEW_PENDING)
                .repos(
                    List.of(
                        new TaskRepo("demo", root.toString(), null, "http://mr/1"),
                        new TaskRepo("web", "/wt-web", null, "http://mr/2")))
                .build());
    when(world.notes().notes(anyString(), eq("http://mr/1")))
        .thenReturn(new Answer<>(Optional.of(List.of()), TokenUsage.NONE));
    when(world.notes().notes(anyString(), eq("http://mr/2")))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    List.of(
                        RequestNote.defaults()
                            .withAuthor("coderabbitai")
                            .withKind(AuthorKind.BOT))),
                TokenUsage.NONE));

    world.ships().ship("ABC-42");

    assertThat(replies).content().contains("Author: bot coderabbitai").doesNotContain("unknown");
  }

  @Test
  void leavesAnUnknownBlockUnknownWhenTheHostCannotBeRead() throws Exception {
    Path replies = root.resolve("review_replies.md");
    String drafted = "## http://mr/2#note_9\nAuthor: unknown coderabbitai\n\nDone.\n";
    Files.writeString(replies, drafted);
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", root.toString(), TaskStatus.REVIEW_PENDING)
                .repos(
                    List.of(
                        new TaskRepo("demo", root.toString(), null, "http://mr/1"),
                        new TaskRepo("web", "/wt-web", null, "http://mr/2")))
                .build());
    when(world.notes().notes(anyString(), anyString()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "rate limit exceeded"));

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
              FakeShipWorld.configured()
                  .withArbiter(ConfigFile.ArbiterConfig.defaults().withMode("act")));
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
