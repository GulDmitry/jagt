package dev.jagt.orchestrator.port.host;

import java.nio.file.Path;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** The roots under the data folder; its role parts build the paths below them. */
public class Layout {

  public static final String RECORDS = "records";

  private static final String TASKS = "tasks";

  private final Path data;
  private final Path stateFile;

  public Layout(Path data, @Nullable Path stateFile) {
    this.data = data;
    this.stateFile = stateFile != null ? stateFile : data.resolve("jagt").resolve("state.json");
  }

  /** Everything jagt writes; {@code data} under the root where none is configured. */
  public Path data() {
    return data;
  }

  public Path stateFile() {
    return stateFile;
  }

  /** The folders jagt creates at start. */
  public List<Path> folders() {
    return List.of(
        stateFile.getParent(),
        clone(""),
        tasks(),
        archive(),
        data.resolve(RECORDS),
        memory(),
        logs());
  }

  public Path tasks() {
    return data.resolve(TASKS);
  }

  /** Where a project's checkout of a role's branch is cut for one commit. */
  public Path roleBranchWorktree(String projectKey, String branch) {
    return data.resolve("role-branches").resolve(projectKey + "-" + branch.replace('/', '-'));
  }

  /** Where a project named by url is cloned. */
  public Path clone(String projectKey) {
    return data.resolve("projects").resolve(projectKey);
  }

  public Path archive() {
    return data.resolve("archive");
  }

  public Path memory() {
    return data.resolve("memory");
  }

  public Path logs() {
    return data.resolve("logs");
  }
}
