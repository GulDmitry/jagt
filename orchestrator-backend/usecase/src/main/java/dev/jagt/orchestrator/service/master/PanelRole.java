package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.service.worktree.WorktreeFiles;
import java.util.List;
import java.util.Optional;

/**
 * {@code model} blank reads with the Master's own model; {@code applies} empty reads every round;
 * {@code unless} names a role whose reading this one yields to, blank where none.
 */
public record PanelRole(
    String name, String question, String model, List<String> applies, String unless) {

  String modelOr(String masters) {
    return model.isBlank() ? masters : model;
  }

  /**
   * True where the changed paths are unknown; a {@code !} glob names paths the role never reads.
   */
  boolean reads(Optional<List<String>> changed) {
    if (applies.isEmpty() || changed.isEmpty()) {
      return true;
    }
    List<String> never =
        applies.stream()
            .filter(glob -> glob.startsWith("!"))
            .map(glob -> glob.substring(1))
            .toList();
    List<String> only = applies.stream().filter(glob -> !glob.startsWith("!")).toList();
    List<String> left =
        changed.get().stream()
            .filter(path -> WorktreeFiles.firstMatching(never, List.of(path)).isEmpty())
            .toList();
    return only.isEmpty() ? !left.isEmpty() : WorktreeFiles.firstMatching(only, left).isPresent();
  }
}
