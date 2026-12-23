package dev.jagt.orchestrator.command;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReachOffers;
import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.service.task.TaskViews;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewRepliesReportTest {

  @TempDir private Path root;
  private final ConfigService config = mock(ConfigService.class);
  private StateService state;
  private ReviewRepliesReport report;

  @BeforeEach
  void reportReadsTheDraftsOfTheTasksInTheState() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    state = stateService().withRoot(root).build();
    report =
        new ReviewRepliesReport(
            new TaskViews(
                state,
                config,
                new Rounds(
                    config,
                    _ -> false,
                    new ReachOffers(() -> false, () -> false, _ -> null, Facts.Host::defaults),
                    _ -> null,
                    new Checkers(new TaskChart(Composition.builtIn()))),
                new FakeClock(),
                new FlowRules(new TaskChart(Composition.builtIn()))),
            state,
            new ReviewDrafts(config, mock(CodeHost.class)));
  }

  @Nested
  class ReplyDisplay {
    @Test
    void showsEachCommentWithTheVerdictAndTheReplyThatWillBeSentForIt() throws IOException {
      Path worktree = Files.createDirectories(root.resolve("wt"));
      Files.writeString(
          worktree.resolve("review_replies.md"),
          """
          ## !12 thread 1
          > extract the grid cases into a separate parameterized test
          NO CHANGE - buildsTheGrid already is one, and its cases live in grids().

          ## src/Grid.kt:56
          > the canonical row count is wrong
          FIXED - Measured it and pinned the count.
          """);
      state.putTask(
          "ABC-1", aliasedTask("alpha", worktree.toString(), TaskStatus.REVIEW_PENDING).build());

      String out = report.render("a1");

      assertThat(out)
          .contains(
              "  1 · NO CHANGE · !12 thread 1",
              "      > extract the grid cases into a separate parameterized test",
              "      buildsTheGrid already is one, and its cases live in grids().",
              "  2 · FIXED · src/Grid.kt:56");
    }

    @Test
    void keepsWhatTheAgentWroteOutsideThePrescribedShape() throws IOException {
      Path worktree = Files.createDirectories(root.resolve("wt"));
      Files.writeString(
          worktree.resolve("review_replies.md"),
          "the bot reviewed a stale diff of that file\n\n## thread 1\nFIXED - Renamed it.\n");
      state.putTask(
          "ABC-1", aliasedTask("alpha", worktree.toString(), TaskStatus.REVIEW_PENDING).build());

      String out = report.render("a1");

      assertThat(out).contains("the bot reviewed a stale diff of that file");
    }

    @Test
    void marksBlockWhoseVerdictTheAgentLeftOutRatherThanDroppingIt() throws IOException {
      Path worktree = Files.createDirectories(root.resolve("wt"));
      Files.writeString(
          worktree.resolve("review_replies.md"),
          "## thread 1\n> the canonical row count is wrong\nMeasured it two rounds ago.\n");
      state.putTask(
          "ABC-1", aliasedTask("alpha", worktree.toString(), TaskStatus.REVIEW_PENDING).build());

      String out = report.render("a1");

      assertThat(out).contains("  1 · no verdict · thread 1", "      Measured it two rounds ago.");
    }

    @Test
    void showsOnlyTheNamedTasksDraftsAndNoBlankLineBetweenTheHeaderAndTheFirstComment()
        throws IOException {
      Path first = Files.createDirectories(root.resolve("wt1"));
      Path second = Files.createDirectories(root.resolve("wt2"));
      Files.writeString(
          first.resolve("review_replies.md"),
          """
          ## src/One.kt:1
          > first task comment
          FIXED - done in the first.
          """);
      Files.writeString(
          second.resolve("review_replies.md"),
          """
          ## src/Two.kt:2
          > second task comment
          FIXED - done in the second.
          """);
      state.putTask(
          "ABC-1", aliasedTask("alpha", first.toString(), TaskStatus.REVIEW_PENDING).build());
      state.putTask(
          "ABC-2",
          TaskStateBuilder.of("alpha", second.toString(), TaskStatus.REVIEW_PENDING)
              .ticket(tb -> tb.alias("a2"))
              .build());

      String out = report.render("a2");

      assertThat(out)
          .contains("nothing is posted until `ship a2`\n\n  1 · FIXED · src/Two.kt:2")
          .doesNotContain("first task comment");
    }
  }

  @Nested
  class ShippingState {
    @Test
    void saysSoWhenTheRoundThoseRepliesWereWrittenForIsAlreadyShipped() throws IOException {
      Path worktree = Files.createDirectories(root.resolve("wt"));
      Files.setLastModifiedTime(
          Files.writeString(
              worktree.resolve("review_replies.md"), "## thread 1\nFIXED - Renamed it.\n"),
          java.nio.file.attribute.FileTime.fromMillis(1_000));
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("alpha", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .ticket(tb -> tb.alias("a1"))
              .round(rb -> rb.mrCreatedAt(2_000))
              .build());

      String out = report.render("a1");

      assertThat(out).contains("drafted in a round already shipped", "Renamed it.");
    }

    @Test
    void saysNothingIsPostedUntilTheRoundIsShipped() throws IOException {
      Path worktree = Files.createDirectories(root.resolve("wt"));
      Files.writeString(
          worktree.resolve("review_replies.md"), "## thread 1\nFIXED - Renamed it.\n");
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("alpha", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .ticket(tb -> tb.alias("a1").title("Widget layout is off"))
              .build());

      String out = report.render("a1");

      assertThat(out)
          .startsWith(
              "review replies drafted for a1 · Widget layout is off — nothing is posted until `ship"
                  + " a1`");
    }
  }

  @Nested
  class NoDraftsAndRefusals {
    @Test
    void saysSoWhenTheNamedTaskHasDraftedNothing() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("alpha", root.resolve("wt").toString(), TaskStatus.REVIEW_PENDING)
              .ticket(tb -> tb.alias("a1"))
              .build());

      String out = report.render("a1");

      assertThat(out)
          .isEqualTo("a1 has no drafted replies — review_replies.md is not in its worktree.");
    }

    @Test
    void refusesTaskItDoesNotKnow() {

      String out = report.render("zz");

      assertThat(out).isEqualTo("no task `zz`.");
    }

    @Test
    void namedNoTaskItShowsEveryRoundThatIsHoldingDrafts() throws IOException {
      Path drafting = Files.createDirectories(root.resolve("wt1"));
      Files.writeString(
          drafting.resolve("review_replies.md"), "## thread 1\nFIXED - Renamed it.\n");
      state.putTask(
          "ABC-1", aliasedTask("alpha", drafting.toString(), TaskStatus.REVIEW_PENDING).build());
      state.putTask(
          "ABC-2",
          TaskStateBuilder.of("alpha", root.resolve("wt2").toString(), TaskStatus.IN_PROGRESS)
              .ticket(tb -> tb.alias("a2"))
              .build());

      String out = report.render("");

      assertThat(out).contains("review replies drafted for a1").doesNotContain("a2");
    }

    @Test
    void saysWhenNoRoundAnywhereHasDraftedAnything() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("alpha", root.resolve("wt").toString(), TaskStatus.REVIEW_PENDING)
              .ticket(tb -> tb.alias("a1"))
              .build());

      String out = report.render(null);

      assertThat(out)
          .isEqualTo("no drafted review replies: no task is carrying a review_replies.md.");
    }

    @Test
    void saysNoRoundIsHoldingDraftsWhereTheFileHoldsOnlyBlankLines() throws IOException {
      Path worktree = Files.createDirectories(root.resolve("wt"));
      Files.writeString(worktree.resolve("review_replies.md"), "  \n\n");
      state.putTask(
          "ABC-1", aliasedTask("alpha", worktree.toString(), TaskStatus.REVIEW_PENDING).build());

      String out = report.render("");

      assertThat(out)
          .isEqualTo("no drafted review replies: no task is carrying a review_replies.md.");
    }
  }
}
