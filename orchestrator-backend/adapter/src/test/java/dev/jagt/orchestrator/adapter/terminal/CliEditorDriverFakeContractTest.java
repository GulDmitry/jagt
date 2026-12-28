package dev.jagt.orchestrator.adapter.terminal;

import dev.jagt.orchestrator.port.terminal.EditorDriver;
import dev.jagt.orchestrator.testing.FakeEditorDriver;
import java.util.List;
import java.util.stream.Stream;

class CliEditorDriverFakeContractTest extends CliEditorDriverContractTest {

  private final FakeEditorDriver diffing = FakeEditorDriver.diffing();
  private final FakeEditorDriver opening = FakeEditorDriver.opening();

  @Override
  EditorDriver withDiffCommand() {
    return diffing;
  }

  @Override
  EditorDriver withoutDiffCommand() {
    return opening;
  }

  @Override
  List<String> launched() {
    return Stream.concat(diffing.launched().stream(), opening.launched().stream()).toList();
  }
}
