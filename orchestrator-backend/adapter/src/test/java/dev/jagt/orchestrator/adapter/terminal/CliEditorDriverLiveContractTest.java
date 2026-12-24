package dev.jagt.orchestrator.adapter.terminal;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.config.ToolchainProperties;
import dev.jagt.orchestrator.port.terminal.EditorDriver;
import java.util.List;

class CliEditorDriverLiveContractTest extends CliEditorDriverContractTest {

  private static final ToolchainProperties EDITOR =
      ToolchainProperties.defaults().withEditorCommand(List.of("sh"));

  private final FakeProcesses processes = new FakeProcesses();

  @Override
  EditorDriver withDiffCommand() {
    return new CliEditorDriver(processes, EDITOR.withEditorDiffCommand(List.of("sh")));
  }

  @Override
  EditorDriver withoutDiffCommand() {
    return new CliEditorDriver(processes, EDITOR);
  }

  @Override
  List<String> launched() {
    return processes.issued().stream().flatMap(command -> command.stream().skip(1)).toList();
  }
}
