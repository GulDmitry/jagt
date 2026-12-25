package dev.jagt.orchestrator.service.relay;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.relay.TestInstructionWriterBuilder.instructionWriter;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.instruction.Instruction.Placement;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstructionWriterImportTest {

  @TempDir private Path root;

  private InstructionWriter writer;
  private Path context;

  @BeforeEach
  void opensTaskBeforeTheLedgerWithItsContextFile() throws IOException {
    var state = stateService().withRoot(root).build();
    CarriedBlock carryingNothing = mock(CarriedBlock.class, call -> call.getArgument(0));
    writer = instructionWriter().build(state, carryingNothing, new FakeClock());
    Path worktree = Files.createDirectories(root.resolve("ABC-42-demo"));
    context = worktree.resolve("task_context.md");
    state.putTask(
        "ABC-42", TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.IN_PROGRESS).build());
  }

  @Test
  @Tag("scenario:instruction-ledger/a-task-opened-before-the-ledger-is-imported-once")
  void importsFileOfTaskOpenedBeforeTheLedgerAsItsFirstStandingInstruction() throws IOException {
    Files.writeString(context, "Resolve the conflict.");

    writer.add("ABC-42", "Keep both imports.", Placement.ADDED);

    assertThat(Files.readString(context))
        .isEqualTo(
            """
            Resolve the conflict.

            --- added by jagt; the instruction above still stands ---

            Keep both imports.\
            """);
  }

  @Test
  @Tag("scenario:instruction-ledger/a-task-opened-before-the-ledger-is-imported-once")
  void readsTheFileOnlyOnceWhenTheLedgerHoldsTheImport() throws IOException {
    Files.writeString(context, "Resolve the conflict.");
    writer.add("ABC-42", "Keep both imports.", Placement.ADDED);
    Files.writeString(context, "edited by someone else");

    writer.add("ABC-42", "Name it Export.", Placement.ADDED);

    assertThat(Files.readString(context))
        .isEqualTo(
            """
            Resolve the conflict.

            --- added by jagt; the instruction above still stands ---

            Keep both imports.

            --- added by jagt; the instruction above still stands ---

            Name it Export.\
            """);
  }

  @Test
  @Tag("scenario:instruction-ledger/a-task-opened-before-the-ledger-is-imported-once")
  void importsNothingFromBlankFile() throws IOException {
    Files.writeString(context, "  \n");

    writer.add("ABC-42", "Keep both imports.", Placement.ADDED);

    assertThat(Files.readString(context)).isEqualTo("Keep both imports.");
  }

  @Test
  @Tag("scenario:instruction-ledger/a-task-opened-before-the-ledger-is-imported-once")
  void importsFileBeforeSessionStartsOnTaskOpenedBeforeTheLedger() throws IOException {
    Files.writeString(context, "Resolve the conflict.");

    writer.render("ABC-42");
    Files.writeString(context, "edited by someone else");
    writer.add("ABC-42", "Keep both imports.", Placement.ADDED);

    assertThat(Files.readString(context)).startsWith("Resolve the conflict.");
  }

  @Test
  @Tag("scenario:instruction-ledger/a-task-opened-before-the-ledger-is-imported-once")
  void importsFileBeforeFreshSessionStartsOnTaskOpenedBeforeTheLedger() throws IOException {
    Files.writeString(context, "Resolve the conflict.");

    writer.renderCarried("ABC-42");
    Files.writeString(context, "edited by someone else");
    writer.add("ABC-42", "Keep both imports.", Placement.ADDED);

    assertThat(Files.readString(context)).startsWith("Resolve the conflict.");
  }
}
