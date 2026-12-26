package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PanelReviewRolesTest {

  @TempDir private Path stateRoot;
  @TempDir private Path worktree;

  private final MasterBriefs briefs = mock(MasterBriefs.class);
  private final ChargedReviews reviews = mock(ChargedReviews.class);
  private final RoleYields yields = mock(RoleYields.class);
  private final RoundSources sources = mock(RoundSources.class, RETURNS_DEEP_STUBS);
  private final QuotedRound emptyRead = new QuotedRound("", "", "", "", List.of(), "");
  private final Judgement ready =
      new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE);
  private final ConfigFile.ArbiterConfig judge =
      new ConfigFile.ArbiterConfig("judge", null, null, null, null);

  private PanelReview panel;
  private TaskState reviewPending;

  @BeforeEach
  void wirePanel() {
    reviewPending =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    MasterReview stored =
        new MasterReview(new ReviewSeal(stateService().withRoot(stateRoot).build()));
    panel = new PanelReview(reviews, briefs, sources, stored, yields);
    when(sources.quotes().round("ABC-1", reviewPending)).thenReturn(Optional.of(emptyRead));
    when(sources.reviewed()).thenReturn(new ReviewedRounds());
    when(reviews.review(eq("ABC-1"), any())).thenReturn(ready);
    when(briefs.author()).thenReturn("");
  }

  @Nested
  class AppliesGlobs {

    @Test
    void skipsTheReadOfRoleWhoseGlobsMatchNoChangedPathAndSaysSoInTheReviewFile() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(
              Optional.of(
                  """
                  | role | question | applies |
                  | designer | is the mark worth it | static/** |
                  | QA | is it tested |\
                  """));
      when(sources.quotes().paths(reviewPending)).thenReturn(Optional.of(List.of("src/Main.java")));

      panel.review("ABC-1", reviewPending, judge);

      verify(reviews, times(1))
          .review(eq("ABC-1"), argThat(round -> round.prompt().contains("QA")));
      verify(reviews, never())
          .review(eq("ABC-1"), argThat(round -> round.prompt().contains("designer")));
      assertThat(worktree.resolve(MasterReview.FILE))
          .content()
          .contains("# skipped [designer] no changed path matches static/**\n")
          .doesNotContain("skipped [QA]")
          .endsWith("VERDICT: ready\n");
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = ';',
        value = {"docs/rules.md;config/app.yml;false", "README.md;src/Main.java;true"})
    void skipsRoleWhereEveryChangedPathIsOneItNeverReads(
        String first, String second, boolean read) {
      PanelRole qa =
          new PanelRole(
              "QA", "is it tested", "", List.of("**/*.java", "!**/*.md", "!**/*.yml"), "");

      assertThat(qa.reads(Optional.of(List.of(first, second)))).isEqualTo(read);
    }

    @Test
    void readsRoundByRoleWithGlobsWhereTheChangedPathsCouldNotBeRead() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(
              Optional.of(
                  """
                  | role | question | applies |
                  | designer | is the mark worth it | static/** |
                  | QA | is it tested |\
                  """));
      when(sources.quotes().paths(reviewPending)).thenReturn(Optional.empty());

      panel.review("ABC-1", reviewPending, judge);

      verify(reviews).review(eq("ABC-1"), argThat(round -> round.prompt().contains("designer")));
    }

    @Test
    void readsRoundByEveryRoleWhereNoRolesGlobsMatchIt() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(
              Optional.of(
                  "| role | question | applies |\n"
                      + "| designer | is the mark worth it | static/** |"));
      when(sources.quotes().paths(reviewPending)).thenReturn(Optional.of(List.of("src/Main.java")));

      panel.review("ABC-1", reviewPending, judge);

      verify(reviews).review(eq("ABC-1"), argThat(round -> round.prompt().contains("designer")));
    }

    @Test
    void readsNoChangedPathsWhereNoRoleScopesItselfByGlobs() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(
              Optional.of(
                  """
                  | role | question |
                  | chaplain | should it exist |
                  | developer | is the code right |\
                  """));

      panel.review("ABC-1", reviewPending, judge);

      verify(sources.quotes(), never()).paths(reviewPending);
    }
  }

  @Nested
  class YieldingRows {

    private static final String BRIEF =
        """
        | role | the question it asks | unless |
        |------|----------------------|--------|
        | architect | is the architecture held | |
        | developer | is the code right | code-reviewer |
        """;

    private static final String BOTH =
        """
        | role | the question it asks | applies | unless |
        |------|----------------------|---------|--------|
        | architect | is the architecture held | | |
        | QA | is it tested right | `!**/*.md` | code-reviewer |
        """;

    @BeforeEach
    void briefedWithTheYieldingRow() {
      when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of(BRIEF));
    }

    @Test
    void skipsRowWhereItYieldsToTheRoleItNames() throws Exception {
      when(yields.yields("code-reviewer", reviewPending)).thenReturn(true);

      panel.review("ABC-1", reviewPending, judge);

      verify(reviews, never())
          .review(eq("ABC-1"), argThat(round -> round.prompt().contains("developer")));
      assertThat(Files.readString(worktree.resolve(MasterReview.FILE)))
          .contains("# skipped [developer] the code-reviewer role reads it\n");
    }

    @Test
    void readsEveryRowWhereNoRowYields() {
      panel.review("ABC-1", reviewPending, judge);

      verify(reviews, times(2)).review(eq("ABC-1"), any());
    }

    @Test
    void skippedLineNamesTheRoleItYieldsToWhereRowHasBothAppliesAndUnless() throws Exception {
      when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of(BOTH));
      when(sources.quotes().paths(reviewPending)).thenReturn(Optional.of(List.of("src/A.java")));
      when(yields.yields("code-reviewer", reviewPending)).thenReturn(true);

      panel.review("ABC-1", reviewPending, judge);

      assertThat(Files.readString(worktree.resolve(MasterReview.FILE)))
          .contains("# skipped [QA] the code-reviewer role reads it\n");
    }

    @Test
    void skippedLineNamesTheGlobWhereRowHasBothAndTheRoleItYieldsToIsOff() throws Exception {
      when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of(BOTH));
      when(sources.quotes().paths(reviewPending)).thenReturn(Optional.of(List.of("docs/A.md")));

      panel.review("ABC-1", reviewPending, judge);

      assertThat(Files.readString(worktree.resolve(MasterReview.FILE)))
          .contains("# skipped [QA] no changed path matches !**/*.md\n");
    }
  }
}
