package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.FixedBugCommits.Commit;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class FixedBugCommitsTest {

  private static final String SHA = "0123456789abcdef0123456789abcdef01234567";

  @Nested
  class CaseTrailerRules {
    @Test
    void defectFamilyCommitWithoutCaseTrailerFails() {
      Commit fix = new Commit(SHA, "A fix\n\nDefect-family: B\n", List.of("build.gradle"));

      assertThat(FixedBugCommits.defect(fix))
          .isEqualTo("012345678 carries Defect-family and no Case trailer");
    }

    @Test
    void caseTrailerWithoutScenarioNameFails() {
      Commit fix =
          new Commit(SHA, "A fix\n\nDefect-family: B\nCase: new\n", List.of("build.gradle"));

      assertThat(FixedBugCommits.defect(fix)).contains("no Case trailer");
    }

    @Test
    void mainCodeFixWithNewCaseAndNoOpenspecFileFails() {
      Commit fix =
          new Commit(
              SHA,
              "A fix\n\nDefect-family: B\nCase: new a stopped task resumes\n",
              List.of("orchestrator-backend/src/main/java/A.java"));

      assertThat(FixedBugCommits.defect(fix))
          .isEqualTo("012345678 fixes main code with no openspec file and no Case: existing");
    }

    @Test
    void mainCodeFixWithOpenspecFilePasses() {
      Commit fix =
          new Commit(
              SHA,
              "A fix\n\nDefect-family: B\nCase: new a stopped task resumes\n",
              List.of(
                  "orchestrator-backend/src/main/java/A.java",
                  "openspec/changes/abc/specs/board/spec.md"));

      assertThat(FixedBugCommits.defect(fix)).isEmpty();
    }

    @Test
    void mainCodeFixNamingAnExistingScenarioPasses() {
      Commit fix =
          new Commit(
              SHA,
              "A fix\n\nDefect-family: B\nCase: existing a stopped task resumes\n",
              List.of("orchestrator-backend/src/main/java/A.java"));

      assertThat(FixedBugCommits.defect(fix)).isEmpty();
    }

    @Test
    void buildFixWithCaseNonePasses() {
      Commit fix =
          new Commit(
              SHA,
              "A fix\n\nDefect-family: L\nCase: none\n",
              List.of("orchestrator-backend/build.gradle"));

      assertThat(FixedBugCommits.defect(fix)).isEmpty();
    }

    @Test
    void buildLogicSourceFixWithCaseNonePasses() {
      Commit fix =
          new Commit(
              SHA,
              "A fix\n\nDefect-family: L\nCase: none\n",
              List.of("orchestrator-backend/build-logic/src/main/java/A.java"));

      assertThat(FixedBugCommits.defect(fix)).isEmpty();
    }
  }

  @Nested
  class PostmortemTrailers {
    @Test
    void defectFamilyCommitWithAllPostmortemTrailersPasses() {
      Commit fix =
          new Commit(
              SHA,
              "A fix\n\nDefect-family: B\nWritten: abc1234\nUncaught: no rule test\nUnseen: no lo"
                  + "g\n",
              List.of("build.gradle"));

      assertThat(FixedBugCommits.postmortem(fix)).isEmpty();
    }

    @Test
    void defectFamilyCommitWithoutUncaughtTrailerNamesIt() {
      Commit fix =
          new Commit(
              SHA,
              "A fix\n\nDefect-family: B\nWritten: abc1234\nUnseen: no log\n",
              List.of("build.gradle"));

      assertThat(FixedBugCommits.postmortem(fix))
          .isEqualTo("012345678 carries Defect-family and no Uncaught trailer");
    }

    @Test
    void defectFamilyCommitWithEmptyWrittenAndNoUnseenNamesBoth() {
      Commit fix =
          new Commit(
              SHA,
              "A fix\n\nDefect-family: B\nWritten: \nUncaught: no rule test\n",
              List.of("build.gradle"));

      assertThat(FixedBugCommits.postmortem(fix))
          .contains("no Written trailer")
          .contains("no Unseen trailer");
    }

    @Test
    void defectFamilyCommitWithEveryInvestigationTrailerPasses() {
      Commit fix =
          new Commit(
              SHA,
              """
              A fix

              Defect-family: B
              Kind: core
              Holds: today
              Prevents: a rule test
              Spec: gap openspec/specs/board/spec.md#A card shows its owner
              Class: stop writers
              """,
              List.of("build.gradle"));

      assertThat(FixedBugCommits.investigation(fix)).isEmpty();
    }

    @Test
    void defectFamilyCommitWithoutSpecOrClassNamesEach() {
      Commit fix =
          new Commit(
              SHA,
              "A fix\n\nDefect-family: B\nKind: core\nHolds: today\nPrevents: a rule test\n",
              List.of("build.gradle"));

      assertThat(FixedBugCommits.investigation(fix))
          .contains("no Spec trailer")
          .contains("no Class trailer");
    }

    @Test
    void specTrailerWithoutVerdictNamesTheCommit() {
      Commit fix =
          new Commit(
              SHA,
              """
              A fix

              Defect-family: B
              Kind: core
              Holds: today
              Prevents: a rule test
              Spec: openspec/specs/board/spec.md#A card shows its owner
              Class: x
              """,
              List.of("build.gradle"));

      assertThat(FixedBugCommits.investigation(fix))
          .isEqualTo(
              "012345678 has a Spec trailer that is not gap, weak or broken and an openspec"
                  + " requirement link");
    }

    @Test
    void specTrailerNamingNoRequirementNamesTheCommit() {
      Commit fix =
          new Commit(
              SHA,
              """
              A fix

              Defect-family: B
              Kind: core
              Holds: today
              Prevents: a rule test
              Spec: broken board
              Class: x
              """,
              List.of("build.gradle"));

      assertThat(FixedBugCommits.investigation(fix)).contains("has a Spec trailer");
    }

    @Test
    void defectFamilyCommitWithoutKindHoldsOrPreventsNamesEach() {
      Commit fix = new Commit(SHA, "A fix\n\nDefect-family: B\nHolds: \n", List.of("build.gradle"));

      assertThat(FixedBugCommits.investigation(fix))
          .contains("no Kind trailer")
          .contains("no Holds trailer")
          .contains("no Prevents trailer");
    }
  }

  @Nested
  class UncaughtTrailerRules {
    @Test
    void uncaughtTrailerNamingNoListedLayerNamesTheCommit() {
      Commit fix =
          new Commit(
              SHA,
              "A fix\n\nDefect-family: B\nUncaught: the rule test was missing\n",
              List.of("build.gradle"));

      assertThat(FixedBugCommits.uncaught(fix)).startsWith("012345678 has an Uncaught trailer");
    }

    @Test
    void uncaughtTrailerWithLayerButNoReasonFails() {
      Commit fix =
          new Commit(
              SHA, "A fix\n\nDefect-family: B\nUncaught: review-missed\n", List.of("build.gradle"));

      assertThat(FixedBugCommits.uncaught(fix)).startsWith("012345678");
    }

    @Test
    void uncaughtTrailerStartingWithListedLayerPasses() {
      Commit fix =
          new Commit(
              SHA,
              "A fix\n\nDefect-family: B\nUncaught: test-faked-seam — the fake hid the clock\n",
              List.of("build.gradle"));

      assertThat(FixedBugCommits.uncaught(fix)).isEmpty();
    }

    @Test
    void uncaughtTrailerOutsideDefectFamilyCommitIsNotJudged() {
      Commit feature =
          new Commit(SHA, "A feature\n\nUncaught: whatever\n", List.of("build.gradle"));

      assertThat(FixedBugCommits.uncaught(feature)).isEmpty();
    }

    @Test
    void everyListedLayerIsNamedInTheInvestigationPage() throws IOException {
      String page = Files.readString(Path.of("../docs/defect-investigation.md"));

      assertThat(FixedBugCommits.UNCAUGHT_LAYERS)
          .allSatisfy(layer -> assertThat(page).contains("`" + layer + "`"));
    }
  }

  @Nested
  class CommitScope {
    @Test
    void commitWithoutDefectFamilyIsNotJudged() {
      Commit feature =
          new Commit(SHA, "A feature\n", List.of("orchestrator-backend/src/main/java/A.java"));

      assertThat(FixedBugCommits.defect(feature)).isEmpty();
    }

    @Test
    void logOutputIsSplitIntoCommitsWithTheirFiles() {
      String log =
          "\u001e"
              + SHA
              + "\u001fA fix\n\nCase: none\n\u001f\n\na.txt\nb/c.txt\n"
              + "\u001e"
              + SHA.replace('0', '9')
              + "\u001fSecond\n\u001f\n\nd.txt\n";

      List<Commit> commits = FixedBugCommits.parse(log);

      assertThat(commits)
          .extracting(Commit::files)
          .containsExactly(List.of("a.txt", "b/c.txt"), List.of("d.txt"));
    }

    @Test
    void commitWithoutDefectFamilyNeedsNoPostmortem() {
      Commit feature = new Commit(SHA, "A feature\n", List.of("build.gradle"));

      assertThat(FixedBugCommits.postmortem(feature)).isEmpty();
    }

    @Test
    void commitWithoutDefectFamilyNeedsNoInvestigation() {
      Commit feature = new Commit(SHA, "A feature\n", List.of("build.gradle"));

      assertThat(FixedBugCommits.investigation(feature)).isEmpty();
    }
  }
}
