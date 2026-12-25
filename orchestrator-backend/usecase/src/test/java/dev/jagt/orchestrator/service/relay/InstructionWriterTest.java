package dev.jagt.orchestrator.service.relay;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.relay.TestInstructionWriterBuilder.instructionWriter;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.instruction.Delivery;
import dev.jagt.orchestrator.task.instruction.Instruction;
import dev.jagt.orchestrator.task.instruction.Instruction.Placement;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstructionWriterTest {

  @TempDir private Path root;

  private final CarriedBlock carried = mock(CarriedBlock.class);
  private StateService state;
  private InstructionWriter writer;
  private Path context;

  @BeforeEach
  void opensTaskWithoutInstructions() throws IOException {
    state = stateService().withRoot(root).build();
    writer = instructionWriter().build(state, carried, new FakeClock());
    Path worktree = Files.createDirectories(root.resolve("ABC-42-demo"));
    context = worktree.resolve("task_context.md");
    state.putTask(
        "ABC-42", TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.IN_PROGRESS).build());
  }

  @Test
  @Tag("scenario:instruction-ledger/an-addition-stands-under-the-brief")
  void rendersTheStandingInstructionAsTheWholeFile() throws IOException {
    writer.add("ABC-42", "Build the export.", Placement.STANDING);

    assertThat(Files.readString(context)).isEqualTo("Build the export.");
  }

  @Test
  @Tag("scenario:instruction-ledger/an-addition-stands-under-the-brief")
  void rendersAnAdditionUnderTheBriefSeparatedByTheRule() throws IOException {
    writer.add("ABC-42", "Build the export.", Placement.STANDING);

    writer.add("ABC-42", "Keep both imports.", Placement.ADDED);

    assertThat(Files.readString(context))
        .isEqualTo(
            """
            Build the export.

            --- added by jagt; the instruction above still stands ---

            Keep both imports.\
            """);
  }

  @Test
  void rendersOnlyTheLaterStandingInstructionWhenItReplacesTheEarlierOne() throws IOException {
    writer.add("ABC-42", "Build the export.", Placement.STANDING);

    writer.add("ABC-42", "Review round for !1.", Placement.STANDING);

    assertThat(Files.readString(context)).isEqualTo("Review round for !1.");
  }

  @Test
  @Tag("scenario:instruction-ledger/a-session-takes-what-it-was-told-to-read")
  void marksWhatIsWrittenReadWhenTheSessionIsTold() {
    writer.add("ABC-42", "Build the export.", Placement.STANDING);

    writer.told("ABC-42");

    assertThat(state.task("ABC-42").orElseThrow().instructions().entries())
        .extracting(Instruction::delivery)
        .hasSize(1)
        .allMatch(delivery -> delivery instanceof Delivery.Read);
  }

  @Test
  @Tag("scenario:instruction-ledger/an-addition-stands-under-the-brief")
  void rendersTheCarriedFactsBeneathWhatStands() throws IOException {
    writer.add("ABC-42", "Build the export.", Placement.STANDING);
    TaskState task = state.task("ABC-42").orElseThrow();
    when(carried.after("Build the export.", task)).thenReturn("Build the export.\n\ncarried");

    writer.renderCarried("ABC-42");

    assertThat(Files.readString(context)).isEqualTo("Build the export.\n\ncarried");
  }

  @Test
  @Tag("scenario:instruction-ledger/an-addition-stands-under-the-brief")
  void rendersTheFileFromTheLedgerBeforeSessionStarts() throws IOException {
    writer.add("ABC-42", "Build the export.", Placement.STANDING);
    Files.delete(context);

    writer.render("ABC-42");

    assertThat(Files.readString(context)).isEqualTo("Build the export.");
  }

  @Test
  void writesNoFileWhenNothingStandsAndNothingWasThere() {
    writer.render("ABC-42");

    assertThat(context).doesNotExist();
  }

  @Test
  void refusesTaskThatIsGone() {
    assertThatThrownBy(() -> writer.render("ABC-99")).isInstanceOf(Refusal.class);
  }
}
