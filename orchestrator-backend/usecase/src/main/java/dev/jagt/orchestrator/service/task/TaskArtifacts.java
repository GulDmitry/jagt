package dev.jagt.orchestrator.service.task;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * The documents of a task that sit in its worktree right now, read from disk on every call and kept
 * nowhere.
 */
@Service
@RequiredArgsConstructor
public class TaskArtifacts {

  static final long MAX_BYTES = 1024 * 1024;

  private final StateService state;

  public List<String> present(String taskId) {
    Path worktree = worktree(taskId);
    List<String> names = candidates(worktree);
    return Arrays.stream(Artifact.values())
        .flatMap(artifact -> names.stream().filter(artifact::matches).sorted())
        .toList();
  }

  public String read(String taskId, String name) {
    Path worktree = worktree(taskId);
    if (Arrays.stream(Artifact.values()).noneMatch(one -> one.matches(name))) {
      throw new UnknownArtifact(name);
    }
    Path file = worktree.resolve(name);
    if (!Files.isRegularFile(file)) {
      throw new ArtifactAbsent(name);
    }
    try {
      if (Files.size(file) > MAX_BYTES) {
        throw new ArtifactUnreadable(name + " is over " + MAX_BYTES / 1024 + " KiB");
      }
      return Files.readString(file);
    } catch (IOException e) {
      throw new ArtifactUnreadable("could not read " + name + ": " + e.getMessage(), e);
    }
  }

  private static List<String> candidates(Path worktree) {
    List<String> names = new ArrayList<>();
    if (!Files.isDirectory(worktree)) {
      return names;
    }
    try (Stream<Path> top = Files.list(worktree)) {
      top.filter(Files::isRegularFile).forEach(file -> names.add(file.getFileName().toString()));
    } catch (IOException e) {
      throw new ArtifactUnreadable("could not list " + worktree + ": " + e.getMessage(), e);
    }
    if (Files.isRegularFile(worktree.resolve(Artifact.evidenceReport()))) {
      names.add(Artifact.evidenceReport());
    }
    return names;
  }

  private Path worktree(String taskId) {
    String id = state.canonicalTaskId(taskId);
    return state
        .task(id)
        .map(taskState -> taskState.placement().worktreePath())
        .filter(path -> !path.isBlank())
        .map(Path::of)
        .orElseThrow(() -> Refusal.noSuchTask(taskId));
  }

  /** The name is not one of {@link Artifact}. */
  public static class UnknownArtifact extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    UnknownArtifact(String name) {
      super("'" + name + "' is not a document of a task");
    }
  }

  /** The name is a document of a task, and the worktree holds no such file. */
  public static class ArtifactAbsent extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    ArtifactAbsent(String name) {
      super(name + " is not in the worktree");
    }
  }

  /** The file is there and could not be read, or is too large to. */
  public static class ArtifactUnreadable extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    ArtifactUnreadable(String message, Throwable cause) {
      super(message, cause);
    }

    ArtifactUnreadable(String message) {
      super(message);
    }
  }
}
