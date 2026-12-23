package technical.maintainability.modularity;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.port.terminal.EditorDriver;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import org.junit.jupiter.api.Test;

class HostPortGatesFitnessTest {

  @Test
  void namesCapabilityReachingHostPortWithoutGatingItsOfferOnPresentAndNothingElse() {
    var classes =
        new ClassFileImporter()
            .importClasses(Gated.class, Ungated.class, NoPort.class, OtherGate.class);

    assertThat(HostPortGatesFitness.ungated(classes))
        .containsExactly(
            OtherGate.class.getName()
                + " reaches dev.jagt.orchestrator.port.terminal.EditorDriver without gating its"
                + " offer on present()",
            Ungated.class.getName()
                + " reaches dev.jagt.orchestrator.port.terminal.TerminalDriver without gating its"
                + " offer on present()");
  }

  abstract static class Fixture implements TaskCapability {

    @Override
    public TaskAction action() {
      return TaskAction.FOCUS;
    }

    @Override
    public Outcome run(String taskId) {
      return Outcome.nothing("");
    }
  }

  static final class Gated extends Fixture {

    private final TerminalDriver terminal;

    Gated(TerminalDriver terminal) {
      super();
      this.terminal = terminal;
    }

    @Override
    public boolean offered() {
      return terminal.present();
    }
  }

  static final class Ungated extends Fixture {

    private final TerminalDriver terminal;

    Ungated(TerminalDriver terminal) {
      super();
      this.terminal = terminal;
    }

    @Override
    public Outcome run(String taskId) {
      terminal.bringToFront();
      return Outcome.nothing("");
    }
  }

  static final class NoPort extends Fixture {}

  static final class OtherGate extends Fixture {

    private final EditorDriver editor;

    OtherGate(EditorDriver editor) {
      super();
      this.editor = editor;
    }

    @Override
    public Outcome run(String taskId) {
      return Outcome.nothing(String.valueOf(editor.present()));
    }
  }
}
