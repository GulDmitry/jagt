package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;

import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

class SessionRelayLockTest {

  @TempDir private Path root;

  @Test
  void holdsTheContextLockFromReadingTheFileUntilItIsWritten() throws Exception {
    var state = stateService().withRoot(root).build();
    var wired =
        sessionWorld()
            .withRoot(root)
            .withWindowsAs(Mockito::spy)
            .build(state, SessionHostModel.claude());
    AtomicBoolean heldAtWrite = new AtomicBoolean();
    doAnswer(
            call -> {
              Object lock = call.callRealMethod();
              heldAtWrite.set(Thread.holdsLock(lock));
              return lock;
            })
        .when(wired.windows())
        .contextLock("ABC-42");
    Path worktree = Files.createDirectories(root.resolve("ABC-42-demo"));
    Files.writeString(worktree.resolve("task_context.md"), "Resolve the conflict.");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.DEPLOY_CONFLICT).build());

    wired.relay().relayUnder("ABC-42", "Keep both imports.");

    assertThat(heldAtWrite).isTrue();
  }
}
