package dev.jagt.orchestrator.job.conflict;

import static dev.jagt.orchestrator.job.TestWaitingConflictBuilder.waitingConflict;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConflictHandOffConflictTest {

  @TempDir private Path root;
  private ConflictHandOffWorldModel world;

  @BeforeEach
  void openWorld() {
    world = new ConflictHandOffWorldModel(root);
  }

  @Nested
  class TaskInDeployConflict {

    @BeforeEach
    void seed() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/cases.md.dist"),
          root.resolve("roles/session/cases.md.dist"));
      world
          .state()
          .putTask(
              "ABC-42",
              TaskStateBuilder.of("proj", "/src/ABC-42", TaskStatus.DEPLOY_CONFLICT).build());
    }

    @Test
    void handsConflictToTheSessionAsWorktreeOfItsOwn() {
      world.handle(
          "ABC-42",
          waitingConflict()
              .withStanding(new SessionStanding(TaskStatus.DEPLOY_CONFLICT, "NONE", 0, 0))
              .build());

      verify(world.sessions()).admit("ABC-42", Path.of("/src/ABC-42-deploy"));
      verify(world.sessionRelay()).writeTaskContext(eq("ABC-42"), contains("/src/ABC-42-deploy"));
    }

    @Test
    void watchesTheConflictItJustHandedToTheSessionForProgress() {
      var conflict =
          waitingConflict()
              .withStanding(new SessionStanding(TaskStatus.DEPLOY_CONFLICT, "NONE", 0, 0))
              .build();

      world.handle("ABC-42", conflict);

      world.verifyWatched("ABC-42", conflict);
    }

    @Test
    void handsDeployWhosePipelineWentRedAsFixOfTheMergeResultInItsWorktree() {
      world.handle(
          "ABC-42",
          waitingConflict()
              .withProgress(new Conflict.Progress(0, 0, "d"))
              .withFailure(
                  "red pipeline on the deploy commit: proj 01234567"
                      + " https://git.example.invalid/p/7")
              .withStanding(new SessionStanding(TaskStatus.DEPLOY_CONFLICT, "NONE", 0, 0))
              .build());

      verify(world.sessions()).admit("ABC-42", Path.of("/src/ABC-42-deploy"));
      verify(world.sessionRelay())
          .writeTaskContext(
              eq("ABC-42"),
              contains(
                  "ABC-42 deployed, but its red pipeline on the deploy commit: proj 01234567"));
      verify(world.sessionRelay())
          .writeTaskContext(eq("ABC-42"), contains("Fix the merge result in /src/ABC-42-deploy"));
    }

    @Test
    void handsRevertConflictToTheSessionAsTheRevertWorktreeToResolve() {
      world.handle(
          "ABC-42",
          waitingConflict()
              .withWorktree(Path.of("/src/ABC-42-revert"))
              .withProgress(new Conflict.Progress(2, 0, "r"))
              .withRevert(true)
              .withStanding(new SessionStanding(TaskStatus.DEPLOY_CONFLICT, "NONE", 0, 0))
              .build());

      verify(world.sessions()).admit("ABC-42", Path.of("/src/ABC-42-revert"));
      verify(world.sessionRelay())
          .writeTaskContext(eq("ABC-42"), contains("ABC-42 did not revert"));
    }

    @Test
    void handsNothingAndStopsNothingWhenTheConflictEndedSinceItWasRead() {
      world
          .state()
          .putTask(
              "ABC-42", TaskStateBuilder.of("proj", "/src/ABC-42", TaskStatus.DEPLOYED).build());

      world.handle(
          "ABC-42",
          waitingConflict()
              .withProgress(new Conflict.Progress(0, 0, "d"))
              .withFailure(
                  "red pipeline on the deploy commit: proj 01234567"
                      + " https://git.example.invalid/p/7")
              .withStanding(new SessionStanding(TaskStatus.DEPLOY_CONFLICT, "NONE", 0, 0))
              .build());

      assertThat(world.state().task("ABC-42").orElseThrow().work().stop()).isNull();
      verify(world.sessionRelay(), never()).writeTaskContext(eq("ABC-42"), anyString());
    }
  }
}
