package dev.jagt.orchestrator.job.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.config.review.CodeReviewConfig;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.service.review.UnknownAuthors;
import dev.jagt.orchestrator.service.round.UnansweredFindings;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeCodeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ShipDueMatrixTest {

  private final ShipContent content = mock(ShipContent.class);
  private final TaskStops stops = mock(TaskStops.class);
  private final UnansweredFindings findings = mock(UnansweredFindings.class);
  private final UnknownAuthors authors = mock(UnknownAuthors.class);

  static Stream<Arguments> cells() {
    String person = "## http://mr/1#note_1\nAuthor: person alice\n> rename\nFIXED - Done.\n";
    String bot = "## http://mr/1#note_2\nAuthor: bot review-bot\n> typo\nFIXED - Done.\n";
    String reviewer = "## http://mr/1#note_3\nAuthor: reviewer\n> leak\nFIXED - Done.\n";
    List<String> replyKept = List.of("reply");
    return Stream.of(
        Arguments.of("P1 replies off", false, replyKept, person, true, false),
        Arguments.of("P2 person, mine keeps reply", true, replyKept, person, true, false),
        Arguments.of("P3 person, Master may reply", true, List.of(), person, true, true),
        Arguments.of("B1 bot only, mine keeps reply", true, replyKept, bot, true, true),
        Arguments.of(
            "B1 bot beside a person, mine keeps reply", true, replyKept, bot + person, true, false),
        Arguments.of(
            "C1 code reviewer's blocks alone are nothing to ship",
            true,
            replyKept,
            reviewer,
            false,
            false),
        Arguments.of(
            "C1 code reviewer's blocks hold no ship of the code",
            true,
            replyKept,
            reviewer,
            true,
            true));
  }

  @ParameterizedTest(name = "{0}")
  @Tag("scenario:review-actors/p4-the-reply-is-kept-for-the-human")
  @MethodSource("cells")
  void isDueAsTheMatrixCellSays(
      String cell,
      boolean postReplies,
      List<String> mine,
      String written,
      boolean newWork,
      boolean expected,
      @TempDir Path worktree)
      throws IOException {
    Files.writeString(worktree.resolve("review_replies.md"), written);
    ConfigService configService = mock(ConfigService.class);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ArbiterConfig("act", null, null, mine, null))
                .withCodeReview(CodeReviewConfig.defaults().withPostReviewReplies(postReplies)));
    ReviewDrafts real = new ReviewDrafts(configService, new FakeCodeHost());
    TaskState task =
        TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(content.anythingNew(task)).thenReturn(newWork);
    when(stops.mayShip("ABC-42")).thenReturn(true);

    boolean due =
        new ShipDue(real, stops, content, findings, authors)
            .notDueBecause("ABC-42", task)
            .isEmpty();

    assertThat(due).as(cell).isEqualTo(expected);
  }
}
