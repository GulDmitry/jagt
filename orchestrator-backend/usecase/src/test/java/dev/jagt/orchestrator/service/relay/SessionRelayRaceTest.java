package dev.jagt.orchestrator.service.relay;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.SessionHostModel;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.instruction.Instruction;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionRelayRaceTest {

  @TempDir private Path root;

  @Test
  @Tag("scenario:instruction-ledger/an-addition-stands-under-the-brief")
  void keepsBothAdditionsWhenTheSecondWasAskedFromSnapshotTakenBeforeTheFirst() throws IOException {
    var state = stateService().withRoot(root).build();
    var wired = sessionWorld().withRoot(root).build(state, SessionHostModel.claude());
    Path worktree = Files.createDirectories(root.resolve("ABC-42-demo"));
    Files.writeString(worktree.resolve("task_context.md"), "Resolve the conflict.");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.DEPLOY_CONFLICT).build());
    TaskState staleSnapshot = state.task("ABC-42").orElseThrow();

    wired.relay().relayUnder("ABC-42", "Keep both imports.");
    wired.relay().relayUnder("ABC-42", "Name it Export.");

    assertThat(staleSnapshot.instructions().entries()).isEmpty();
    assertThat(state.task("ABC-42").orElseThrow().instructions().entries())
        .extracting(Instruction::text)
        .containsExactly("Resolve the conflict.", "Keep both imports.", "Name it Export.");
    assertThat(Files.readString(worktree.resolve("task_context.md")))
        .isEqualTo(
            """
            Resolve the conflict.

            --- added by jagt; the instruction above still stands ---

            Keep both imports.

            --- added by jagt; the instruction above still stands ---

            Name it Export.\
            """);
  }
}
