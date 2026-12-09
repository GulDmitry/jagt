package dev.jagt.orchestrator.port.host.layout;

import dev.jagt.orchestrator.port.host.Layout;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** The folder a task with no repository plans in, and where an older version cut it. */
@RequiredArgsConstructor
public class ScratchPaths {

  private static final String SCRATCH = "scratch";

  private final Layout layout;
  private final TaskPaths tasks;

  public Path scratch(String taskSlug) {
    return tasks.task(taskSlug).resolve(SCRATCH);
  }

  /**
   * Whether {@code folder} is where the task's scratch was cut: in its folder, or, for a task an
   * older version cut, {@code scratch/<slug>} wherever that older data folder lay.
   */
  public boolean isScratchOf(Path folder, String taskSlug) {
    Path normal = folder.toAbsolutePath().normalize();
    Path parent = normal.getParent();
    return normal.equals(scratch(taskSlug))
        || (parent != null
            && normal.getFileName().toString().equals(taskSlug)
            && SCRATCH.equals(String.valueOf(parent.getFileName())));
  }

  /** The folder git must not climb out of from a scratch folder, else nothing. */
  public @Nullable Path scratchCeiling(Path folder) {
    Path normal = folder.toAbsolutePath().normalize();
    Path parent = normal.getParent();
    if (parent == null) {
      return null;
    }
    if (SCRATCH.equals(String.valueOf(normal.getFileName()))
        && layout.tasks().equals(parent.getParent())) {
      return layout.tasks();
    }
    return SCRATCH.equals(String.valueOf(parent.getFileName())) ? parent : null;
  }
}
