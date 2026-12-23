package dev.jagt.orchestrator.adapter.terminal;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.terminal.EditorDriver;
import java.nio.file.Path;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "orchestrator.editor", havingValue = "none")
public class NoEditorDriver implements EditorDriver {

  static final String SENTENCE =
      "no editor is chosen: set `editor` in jagt.yml to `cli` and `editorCommand` to your launcher"
          + " to open a worktree.";

  @Override
  public boolean present() {
    return false;
  }

  @Override
  public Optional<String> diffRefusal() {
    return Optional.of(SENTENCE);
  }

  @Override
  public void open(Path path) {
    throw new PortFailure(SENTENCE);
  }

  @Override
  public void openDiff(Path left, Path right) {
    throw new PortFailure(SENTENCE);
  }
}
