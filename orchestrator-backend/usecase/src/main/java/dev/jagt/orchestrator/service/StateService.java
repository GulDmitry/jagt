package dev.jagt.orchestrator.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.flow.ReducingStore;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.port.StateEvents;
import dev.jagt.orchestrator.task.TaskState;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;

/**
 * SSOT for all active tasks. Every mutation rewrites the file atomically, which protects against a
 * TORN file and not against a bad one, so every write keeps the previous version as {@code
 * state.json.bak} and a read that cannot parse the primary recovers from it. It NEVER starts empty
 * over an existing file.
 */
@Service
public class StateService implements ReducingStore {

  private final StateStore store;
  private final TaskReducer reducer;

  public StateService(
      ObjectMapper mapper, OrchestratorPaths paths, TaskReducer reducer, StateEvents events) {
    this.reducer = reducer;
    // A missing primitive defaults to 0/false instead of failing the whole load: adding a `long` to
    // TaskState would otherwise make every older state.json unreadable.
    ObjectMapper lenient =
        mapper.rebuild().disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES).build();
    store = new StateStore(lenient, paths.layout().stateFile(), events);
  }

  public StateFile read() {
    return store.read();
  }

  public Map<String, TaskState> tasks() {
    return read().tasks();
  }

  @Override
  public Optional<TaskState> task(String taskId) {
    return Optional.ofNullable(tasks().get(taskId));
  }

  /**
   * The task id behind an id OR its short alias. An unknown value is returned UNCHANGED, so callers
   * still produce their own "not found" error.
   */
  @Override
  public String canonicalTaskId(String idOrAlias) {
    if (idOrAlias == null || task(idOrAlias).isPresent()) {
      return idOrAlias;
    }
    return tasks().entrySet().stream()
        .filter(e -> idOrAlias.equalsIgnoreCase(e.getValue().ticket().alias()))
        .map(Map.Entry::getKey)
        .findFirst()
        .orElse(idOrAlias);
  }

  public void putTask(String taskId, TaskState state) {
    store.mutate(file -> {
      file.tasks().put(taskId, TaskStamps.stamped(file.tasks().get(taskId), state));
      return file;
    });
  }

  @Override
  public boolean updateTask(String taskId, UnaryOperator<TaskState> update) {
    AtomicBoolean found = new AtomicBoolean();
    store.mutate(file -> {
      TaskState current = file.tasks().get(taskId);
      if (current != null) {
        file.tasks().put(taskId, TaskStamps.stamped(current, update.apply(current)));
        found.set(true);
      }
      return file;
    });
    return found.get();
  }

  @Override
  public boolean reduce(String taskId, BiFunction<TaskReducer, TaskState, TaskState> update) {
    return updateTask(taskId, task -> update.apply(reducer, task));
  }

  /** The reducer behind {@link #reduce}, for a write composed before it reaches the store. */
  public TaskReducer reducer() {
    return reducer;
  }

  public boolean removeTask(String taskId) {
    AtomicBoolean found = new AtomicBoolean();
    store.mutate(file -> {
      found.set(file.tasks().remove(taskId) != null);
      return file;
    });
    return found.get();
  }

  /**
   * The task a caller's working directory belongs to. ANY of its repositories answers, not just the
   * first.
   */
  public Optional<Map.Entry<String, TaskState>> findByWorktree(@Nullable String cwd) {
    if (cwd == null || cwd.isBlank()) {
      return Optional.empty();
    }
    return WorktreeHolders.of(tasks(), cwd);
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record StateFile(Map<String, TaskState> tasks) {

    public StateFile {
      tasks = tasks == null ? new LinkedHashMap<>() : new LinkedHashMap<>(tasks);
    }
  }
}
