package dev.jagt.orchestrator.service.review;

import static dev.jagt.orchestrator.service.review.TestRoundOpenedTaskBuilder.roundOpenedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.CodeReviewConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ReviewDraftsTest {

  private final CodeHost host = mock(CodeHost.class);

  static Stream<Arguments> cells() {
    String person = "## http://mr/1#note_1\nAuthor: person alice\n> rename\nFIXED - Done.\n";
    String bot = "## http://mr/1#note_2\nAuthor: bot review-bot\n> typo\nFIXED - Done.\n";
    String reviewer = "## http://mr/1#note_3\nAuthor: reviewer\n> leak\nFIXED - Done.\n";
    return Stream.of(
        Arguments.of("P1 replies off", false, List.of(), true, person, true),
        Arguments.of("P2 person, Master unasked", true, List.of(), false, person, true),
        Arguments.of(
            "P2 person, filter matches, Master unasked",
            true,
            List.of("alice"),
            false,
            person,
            true),
        Arguments.of("P3 person, Master may reply", true, List.of(), true, person, false),
        Arguments.of("P3 person, filter matches", true, List.of("alice"), true, person, false),
        Arguments.of("P3 person, filter names another", true, List.of("bob"), true, person, true),
        Arguments.of("B1 bot only, Master unasked", true, List.of(), false, bot, false),
        Arguments.of("B1 bot only, filter matches", true, List.of("review-bot"), false, bot, false),
        Arguments.of(
            "B1 bot and person, Master unasked", true, List.of(), false, bot + person, true),
        Arguments.of(
            "B1 bot and person, filter names the bot",
            true,
            List.of("review-bot"),
            true,
            bot + person,
            true),
        Arguments.of("C1 code reviewer only", true, List.of(), false, reviewer, false),
        Arguments.of(
            "C1 code reviewer beside a person", true, List.of(), true, reviewer + person, false),
        Arguments.of(
            "kind unknown stays for the human whatever the Master may do",
            true,
            List.of(),
            true,
            "## http://mr/1#note_6\nAuthor: unknown dana\n> x\nFIXED - Done.\n",
            true),
        Arguments.of(
            "unknown kind reads as a person",
            true,
            List.of(),
            false,
            "## http://mr/1#note_4\nAuthor: robot\n> x\nFIXED - Done.\n",
            true),
        Arguments.of(
            "no author line reads as a person",
            true,
            List.of(),
            false,
            "## http://mr/1#note_5\n> x\nFIXED - Done.\n",
            true));
  }

  @Nested
  class AnnouncementRules {
    @Test
    void announcesNothingForRepliesDraftedBeforeTheOpenRound(@TempDir Path worktree)
        throws IOException {
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n"),
          FileTime.fromMillis(1_000));

      boolean pending =
          DraftFiles.pending(
              roundOpenedTask(worktree).build(),
              TaskStatus.REVIEW_PENDING,
              CodeReviewConfig.defaults());

      assertThat(pending).isFalse();
    }

    @Test
    void announcesRepliesDraftedForTheRoundThatIsStillOpen(@TempDir Path worktree)
        throws IOException {
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n"),
          FileTime.fromMillis(3_000));

      boolean pending =
          DraftFiles.pending(
              roundOpenedTask(worktree).build(),
              TaskStatus.REVIEW_PENDING,
              CodeReviewConfig.defaults());

      assertThat(pending).isTrue();
    }

    @Test
    void keepsAnnouncingRepliesNoShipWillEverPost(@TempDir Path worktree) throws IOException {
      CodeReviewConfig authorFiltered =
          CodeReviewConfig.defaults().withReplyAuthors(List.of("ABC"));
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n"),
          FileTime.fromMillis(1_000));

      boolean pending =
          DraftFiles.pending(
              roundOpenedTask(worktree).build(), TaskStatus.REVIEW_PENDING, authorFiltered);

      assertThat(pending).isTrue();
    }

    @Test
    void keepsAnnouncingRepliesNoShipWillPostAfterTheTaskLeftHandBack(@TempDir Path worktree)
        throws IOException {
      CodeReviewConfig authorFiltered =
          CodeReviewConfig.defaults().withReplyAuthors(List.of("ABC"));
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n"),
          FileTime.fromMillis(3_000));

      boolean pending =
          DraftFiles.pending(
              TaskStateBuilder.of("api", worktree.toString(), TaskStatus.CI_POLLING)
                  .round(rb -> rb.mrCreatedAt(2_000))
                  .build(),
              TaskStatus.CI_POLLING,
              authorFiltered);

      assertThat(pending).isTrue();
    }

    @Test
    void announcesRepliesDraftedInTheInstantTheRoundOpened(@TempDir Path worktree)
        throws IOException {
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n"),
          FileTime.fromMillis(2_000));

      boolean pending =
          DraftFiles.pending(
              roundOpenedTask(worktree).build(),
              TaskStatus.REVIEW_PENDING,
              CodeReviewConfig.defaults());

      assertThat(pending).isTrue();
    }

    @Test
    void announcesRepliesDraftedForTheOpenRoundWhenAskedWithoutTheConfiguration(
        @TempDir Path worktree) throws IOException {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n"),
          FileTime.fromMillis(3_000));

      boolean pending =
          new ReviewDrafts(config, host)
              .pending(roundOpenedTask(worktree).build(), TaskStatus.REVIEW_PENDING);

      assertThat(pending).isTrue();
    }
  }

  @Nested
  class SpentRepliesAndConfig {
    @Test
    void readsTheShipPostingEveryDraftFromTheConfigurationWhenAskedWithoutIt(@TempDir Path worktree)
        throws IOException {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n"),
          FileTime.fromMillis(1_000));

      boolean pending =
          new ReviewDrafts(config, host)
              .pending(roundOpenedTask(worktree).build(), TaskStatus.REVIEW_PENDING);

      assertThat(pending).isFalse();
    }

    @Test
    void countsRepliesDraftedBeforeTheOpenRoundAsSpent(@TempDir Path worktree) throws IOException {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n"),
          FileTime.fromMillis(1_000));

      boolean spent = new ReviewDrafts(config, host).spent(roundOpenedTask(worktree).build());

      assertThat(spent).isTrue();
    }

    @Test
    void neverCountsRepliesAsSpentWhereTheHumanSwitchedPostingOff(@TempDir Path worktree)
        throws IOException {
      ConfigService config = mock(ConfigService.class);
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withCodeReview(
                      ConfigFile.CodeReviewConfig.defaults().withPostReviewReplies(false)));
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n"),
          FileTime.fromMillis(1_000));

      boolean spent = new ReviewDrafts(config, host).spent(roundOpenedTask(worktree).build());

      assertThat(spent).isFalse();
    }
  }

  @Nested
  class DraftHolding {
    @Test
    void holdsDraftsWhereTheFileCarriesRepliesForTheOpenRound(@TempDir Path worktree)
        throws IOException {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n"),
          FileTime.fromMillis(3_000));

      boolean drafted = new ReviewDrafts(config, host).drafted(roundOpenedTask(worktree).build());

      assertThat(drafted).isTrue();
    }

    @Test
    void holdsNoDraftsWhereTheFileIsBlank(@TempDir Path worktree) throws IOException {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      Files.writeString(worktree.resolve("review_replies.md"), "  \n\n");

      boolean drafted = new ReviewDrafts(config, host).drafted(roundOpenedTask(worktree).build());

      assertThat(drafted).isFalse();
    }

    @Test
    void holdsNoDraftsWhereTheRepliesWereShippedWithAnEarlierRound(@TempDir Path worktree)
        throws IOException {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n"),
          FileTime.fromMillis(1_000));

      boolean drafted = new ReviewDrafts(config, host).drafted(roundOpenedTask(worktree).build());

      assertThat(drafted).isFalse();
    }

    @Test
    void holdsDraftsForTheHumanWhereTheMasterMayNotPostToPeople(@TempDir Path worktree)
        throws IOException {
      Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n");
      ConfigService configService = mock(ConfigService.class);
      when(configService.load()).thenReturn(ConfigFile.defaults());

      boolean held =
          new ReviewDrafts(configService, host)
              .heldForHuman(
                  TaskStateBuilder.of("api", worktree.toString(), TaskStatus.REVIEW_PENDING)
                      .build());

      assertThat(held).isTrue();
    }

    @Test
    void holdsNoDraftsWhereTheMasterMayPostToPeopleAndEveryDraftIsPosted(@TempDir Path worktree)
        throws IOException {
      Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n");
      ConfigService configService = mock(ConfigService.class);
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withCodeReview(new ConfigFile.CodeReviewConfig(null, null, null, true, null)));

      boolean held =
          new ReviewDrafts(configService, host)
              .heldForHuman(
                  TaskStateBuilder.of("api", worktree.toString(), TaskStatus.REVIEW_PENDING)
                      .build());

      assertThat(held).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dev.jagt.orchestrator.service.review.ReviewDraftsTest#cells")
    void holdsDraftsForTheHumanAsTheMatrixCellSays(
        String cell,
        boolean postReplies,
        List<String> authors,
        boolean repliesToPeople,
        String drafts,
        boolean expected,
        @TempDir Path worktree)
        throws IOException {
      Files.writeString(worktree.resolve("review_replies.md"), drafts);
      ConfigService configService = mock(ConfigService.class);
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withCodeReview(
                      new ConfigFile.CodeReviewConfig(
                          null, postReplies, authors, repliesToPeople, null)));

      boolean held =
          new ReviewDrafts(configService, host)
              .heldForHuman(
                  TaskStateBuilder.of("api", worktree.toString(), TaskStatus.REVIEW_PENDING)
                      .build());

      assertThat(held).as(cell).isEqualTo(expected);
    }

    @Test
    void holdsNoDraftsWhereTheFileCarriesOnlyTheCodeReviewersBlocks(@TempDir Path worktree)
        throws IOException {
      Files.writeString(
          worktree.resolve("review_replies.md"),
          "## http://mr/1#note_3\nAuthor: reviewer\n> leak\nFIXED - Done.\n");
      ConfigService configService = mock(ConfigService.class);
      when(configService.load()).thenReturn(ConfigFile.defaults());

      boolean drafted =
          new ReviewDrafts(configService, host)
              .drafted(
                  TaskStateBuilder.of("api", worktree.toString(), TaskStatus.REVIEW_PENDING)
                      .build());

      assertThat(drafted).isFalse();
    }
  }

  @Nested
  class DigestRules {
    @Test
    void digestsDifferWhereTheUnspentRepliesDiffer(@TempDir Path worktree) throws IOException {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      TaskState task = roundOpenedTask(worktree).build();
      Path file = worktree.resolve("review_replies.md");
      Files.setLastModifiedTime(
          Files.writeString(file, "> rename\n\nDone.\n"), FileTime.fromMillis(3_000));
      String first = new ReviewDrafts(config, host).unspentDigest(task).orElseThrow();
      Files.writeString(file, "> rename\n\nDone.\n\n> retry\n\nKept.\n");

      String second = new ReviewDrafts(config, host).unspentDigest(task).orElseThrow();

      assertThat(second).isNotEqualTo(first);
    }

    @Test
    void digestsNothingWhereNoRepliesAreUnspent(@TempDir Path worktree) throws IOException {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n"),
          FileTime.fromMillis(1_000));

      assertThat(new ReviewDrafts(config, host).unspentDigest(roundOpenedTask(worktree).build()))
          .isEmpty();
    }

    @Test
    void digestsRepliesEvenWhereTheFileCannotBeRead(@TempDir Path worktree) throws IOException {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      Path file = Files.writeString(worktree.resolve("review_replies.md"), "> rename\n\nDone.\n");
      Files.setPosixFilePermissions(file, java.util.Set.of());

      assertThat(
              new ReviewDrafts(config, host)
                  .unspentDigest(
                      TaskStateBuilder.of("api", worktree.toString(), TaskStatus.REVIEW_PENDING)
                          .round(rb -> rb.mrCreatedAt(0))
                          .build()))
          .isPresent();
    }
  }

  @Nested
  class ResolvedThreads {
    private static final String TWO_THREADS =
        """
        ## http://mr/1#note_11
        Author: person alice
        > rename
        FIXED - Renamed.

        ## http://mr/1#note_12
        Author: person alice
        > null check
        NO CHANGE - The caller guarantees it.
        """;

    static Stream<Arguments> hostAnswers() {
      return Stream.of(
          Arguments.of(
              "every thread resolved",
              new Answer<>(Optional.of(List.<String>of()), TokenUsage.NONE),
              new Answer<>(Optional.of(List.of("11", "12")), TokenUsage.NONE),
              true,
              false,
              false),
          Arguments.of(
              "one thread resolved, the other open",
              new Answer<>(Optional.of(List.of("12")), TokenUsage.NONE),
              new Answer<>(Optional.of(List.of("11")), TokenUsage.NONE),
              false,
              true,
              true),
          Arguments.of(
              "a follow-up under the linked note",
              new Answer<>(Optional.of(List.of("13")), TokenUsage.NONE),
              new Answer<>(Optional.of(List.<String>of()), TokenUsage.NONE),
              false,
              true,
              true),
          Arguments.of(
              "the thread's newest note is jagt's own and it is unresolved",
              new Answer<>(Optional.of(List.<String>of()), TokenUsage.NONE),
              new Answer<>(Optional.of(List.<String>of()), TokenUsage.NONE),
              false,
              true,
              true),
          Arguments.of(
              "host cannot say",
              Answer.<List<String>>failed(TokenUsage.NONE, "gh exited 1"),
              Answer.<List<String>>failed(TokenUsage.NONE, "gh exited 1"),
              false,
              true,
              true));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hostAnswers")
    void spendsOrKeepsTheFileAsTheHostReportsItsThreads(
        String hostSays,
        Answer<List<String>> unresolved,
        Answer<List<String>> resolved,
        boolean spent,
        boolean drafted,
        boolean held,
        @TempDir Path worktree)
        throws IOException {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      Files.writeString(worktree.resolve("review_replies.md"), TWO_THREADS);
      when(host.unresolvedNotes("api", "http://mr/1")).thenReturn(unresolved);
      when(host.resolvedNotes("api", "http://mr/1")).thenReturn(resolved);
      TaskState task =
          TaskStateBuilder.of("api", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .mrUrl("http://mr/1")
              .build();
      ReviewDrafts drafts = new ReviewDrafts(config, host);

      assertThat(drafts.spent(task)).as(hostSays).isEqualTo(spent);
      assertThat(drafts.drafted(task)).as(hostSays).isEqualTo(drafted);
      assertThat(drafts.heldForHuman(task)).as(hostSays).isEqualTo(held);
    }

    @Test
    void countsNoBlockAsPendingWhereItSaysNoChangeAndHasNoReplyToPost(@TempDir Path worktree)
        throws IOException {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      Files.writeString(
          worktree.resolve("review_replies.md"),
          "## http://mr/1#note_11\nAuthor: person alice\n> rename\nNO CHANGE\n");
      TaskState task =
          TaskStateBuilder.of("api", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .mrUrl("http://mr/1")
              .build();

      assertThat(new ReviewDrafts(config, host).drafted(task)).isFalse();
    }
  }
}
