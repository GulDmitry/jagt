package dev.jagt.orchestrator.adapter.terminal;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.config.ToolchainProperties;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.port.terminal.EditorDriver;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "orchestrator.editor", havingValue = "cli", matchIfMissing = true)
@RequiredArgsConstructor
public class CliEditorDriver implements EditorDriver, StartupCheck {

  static final String NO_DIFF_SENTENCE =
      "orchestrator.editor-diff-command is not set — the editor opens a"
          + " worktree but cannot compare two folders; set it to a folder-diff launcher such as"
          + " [idea, diff] or [meld].";

  private final ProcessRunner processRunner;
  private final ToolchainProperties properties;

  @Override
  public boolean present() {
    List<String> command = properties.editorCommand();
    return command != null && !command.isEmpty();
  }

  @Override
  public List<Problem> problems() {
    return Stream.of(
            present()
                ? problems(properties.editorCommand(), "orchestrator.editor-command")
                : List.<Problem>of(),
            diffIsSet()
                ? problems(properties.editorDiffCommand(), "orchestrator.editor-diff-command")
                : List.<Problem>of())
        .flatMap(List::stream)
        .toList();
  }

  private static List<Problem> problems(@Nullable List<String> configured, String configKey) {
    try {
      launcher(configured, configKey);
      return List.of();
    } catch (IllegalStateException missing) {
      return List.of(new Problem(configKey, String.valueOf(missing.getMessage())));
    }
  }

  @Override
  public void open(Path path) {
    List<String> command = launcher(properties.editorCommand(), "orchestrator.editor-command");
    command.add(path.toString());
    processRunner.runDetached(null, command);
  }

  private boolean diffIsSet() {
    List<String> diff = properties.editorDiffCommand();
    return diff != null && !diff.isEmpty();
  }

  @Override
  public Optional<String> diffRefusal() {
    return diffIsSet() ? Optional.empty() : Optional.of(NO_DIFF_SENTENCE);
  }

  @Override
  public void openDiff(Path left, Path right) {
    if (!diffIsSet()) {
      throw new PortFailure(NO_DIFF_SENTENCE);
    }
    List<String> command =
        launcher(properties.editorDiffCommand(), "orchestrator.editor-diff-command");
    command.add(left.toString());
    command.add(right.toString());
    processRunner.runDetached(null, command);
  }

  /** The sentence names the key to set, not the binary the human never chose. */
  private static List<String> launcher(@Nullable List<String> configured, String configKey) {
    if (configured == null || configured.isEmpty() || configured.getFirst().isBlank()) {
      throw new PortFailure(
          configKey
              + " is empty — set it to the launcher of the editor you"
              + " want jagt to open worktrees with.");
    }
    String binary = Executables.resolve(configured.getFirst());
    if (Executables.unresolved(binary)) {
      throw new PortFailure(
          configKey
              + ": '"
              + binary
              + "' is not on PATH nor in the usual"
              + " install directories — install its launcher or set the key to a full path.");
    }
    List<String> command = new ArrayList<>(configured);
    command.set(0, binary);
    return command;
  }
}
