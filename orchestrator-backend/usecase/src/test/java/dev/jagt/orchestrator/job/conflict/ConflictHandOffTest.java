package dev.jagt.orchestrator.job.conflict;

import static dev.jagt.orchestrator.job.TestWaitingConflictBuilder.waitingConflict;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.task.deploy.Conflict;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConflictHandOffTest {

  @TempDir private Path root;
  private ConflictHandOffWorldModel world;

  @BeforeEach
  void openWorld() {
    world = new ConflictHandOffWorldModel(root);
  }

  @Test
  void handsConflictOnlyOnce() {
    world.alreadyHanded("ABC-42");

    world.handle("ABC-42", waitingConflict().build());

    verify(world.sessionRelay(), never()).writeTaskContext(eq("ABC-42"), anyString());
  }

  @Test
  void watchesHandedConflictForProgress() {
    var conflict = waitingConflict().build();
    world.alreadyHanded("ABC-42");

    world.handle("ABC-42", conflict);

    world.verifyWatched("ABC-42", conflict);
  }

  @Test
  void finishesNothingWhilePathsRemainUnstaged() {
    world.alreadyHanded("ABC-42");

    world.handle("ABC-42", waitingConflict().build());

    world.verifyFinishedNothing();
  }

  @Test
  void finishesTheDeployOnceTheResolutionIsStagedInFull() {
    world.handle(
        "ABC-42",
        waitingConflict()
            .withStagedInFull(true)
            .withProgress(new Conflict.Progress(0, 7, "d"))
            .build());

    world.verifyFinished("ABC-42", Path.of("/src/ABC-42-deploy"));
  }

  @Test
  void finishesTheDeployOfHandedConflictOnceTheResolutionIsStagedInFull() {
    world.alreadyHanded("ABC-42");

    world.handle(
        "ABC-42",
        waitingConflict()
            .withStagedInFull(true)
            .withProgress(new Conflict.Progress(0, 7, "d"))
            .build());

    world.verifyFinished("ABC-42", Path.of("/src/ABC-42-deploy"));
  }
}
