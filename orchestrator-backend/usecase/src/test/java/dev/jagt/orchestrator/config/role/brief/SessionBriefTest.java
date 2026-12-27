package dev.jagt.orchestrator.config.role.brief;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SessionBriefTest {

  @Test
  void readsTheHumansCopyOfStepUpToTheNextStep(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(
        root.resolve("roles/session/brief.md"),
        "# Brief\n\n## deploy\n\ncheck it in a browser\n\n## verify\n\nrun it\n");
    Files.writeString(
        root.resolve("roles/session/brief.md.dist"), "## deploy\n\ncheck the pipeline\n");
    SessionBrief brief =
        new SessionBrief(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));

    assertThat(brief.section(Step.DEPLOY)).contains("check it in a browser");
  }

  @Test
  void theShipStepRebasesOntoTheMovedTargetBeforeItPushes(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.copy(
        Path.of("../../roles/session/brief.md.dist"), root.resolve("roles/session/brief.md.dist"));
    SessionBrief brief =
        new SessionBrief(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));

    String ship = brief.section(Step.SHIP).orElseThrow();

    assertThat(ship).contains("`git fetch`", "`git rebase`", "`--force-with-lease`");
    assertThat(ship.indexOf("`git rebase`"))
        .isLessThan(ship.indexOf("Push the branch named above"));
    assertThat(ship.indexOf("Push the branch named above"))
        .isLessThan(ship.indexOf("Open the request"));
  }

  @Test
  void appendsTheHumansLinesAfterTheShippedStep(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/brief.md"), "## deploy +\n\ncheck it too\n");
    Files.writeString(
        root.resolve("roles/session/brief.md.dist"), "## deploy\n\ncheck the pipeline\n");
    SessionBrief brief =
        new SessionBrief(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));

    assertThat(brief.section(Step.DEPLOY)).contains("check the pipeline\n\ncheck it too");
  }

  @Test
  void readsTheShippedStepTheHumansCopyLacks(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/brief.md"), "## verify\n\nrun it\n");
    Files.writeString(
        root.resolve("roles/session/brief.md.dist"), "## deploy\n\ncheck the pipeline\n");
    SessionBrief brief =
        new SessionBrief(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));

    assertThat(brief.section(Step.DEPLOY)).contains("check the pipeline");
  }

  @Test
  void readsTheShippedBriefWhereNoneWasCopied(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(
        root.resolve("roles/session/brief.md.dist"), "## deploy\n\ncheck the pipeline\n");
    SessionBrief brief =
        new SessionBrief(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));

    assertThat(brief.section(Step.DEPLOY)).contains("check the pipeline");
  }

  @Test
  void keepsStepTheHumanEmptiedEmpty(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/brief.md"), "## deploy\n\n## verify\n\nrun it\n");
    Files.writeString(
        root.resolve("roles/session/brief.md.dist"), "## deploy\n\ncheck the pipeline\n");
    SessionBrief brief =
        new SessionBrief(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));

    assertThat(brief.section(Step.DEPLOY)).contains("");
  }

  @Test
  void keepsHeadingThatNamesNoStepInsideItsStep(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(
        root.resolve("roles/session/brief.md"),
        "## ship\n\nshape:\n## <thread link>\nFIXED\n\n## verify\n\nrun it\n");
    SessionBrief brief =
        new SessionBrief(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));

    assertThat(brief.section(Step.SHIP)).contains("shape:\n## <thread link>\nFIXED");
  }

  @Test
  void readsStepAsOneLineForCommandLine(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(
        root.resolve("roles/session/brief.md"), "## start\n\nRead the notes,\n  then work.\n");
    SessionBrief brief =
        new SessionBrief(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));

    assertThat(brief.line(Step.START)).isEqualTo("Read the notes, then work.");
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "START|Read task_notes.md (if present) and task_context.md",
        "START|A carried one keeps the board's status until a change begins",
        "START|answer a question and end your turn unreported",
        "START|then report IN_PROGRESS",
        "CONTEXT|sets up and resets its own state",
        "CONTEXT|and passes twice running",
        "CONTEXT|that work is not yours to build",
        "CONTEXT|jagt runs the project's verify command at hand-back, then these probes",
        "CONTEXT|plan and `unverified` omit it",
        "CONTEXT|Its deploy needed and not done"
      })
  @Tag("scenario:session-brief/a-plan-names-no-verify-command")
  void briefStepTellsSessionTo(Step step, String instruction, @TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.copy(
        Path.of("../../roles/session/brief.md.dist"), root.resolve("roles/session/brief.md.dist"));
    SessionBrief brief =
        new SessionBrief(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));

    assertThat(brief.line(step)).contains(instruction);
  }

  @Test
  @Tag("scenario:session-brief/a-plan-names-its-files")
  void contextStepTellsSessionToListItsFilesInThePlan(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.copy(
        Path.of("../../roles/session/brief.md.dist"), root.resolve("roles/session/brief.md.dist"));
    SessionBrief brief =
        new SessionBrief(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));

    assertThat(brief.line(Step.CONTEXT))
        .contains("List every file approval lets you create as `## Files`")
        .contains("a file left off is quoted to");
  }
}
