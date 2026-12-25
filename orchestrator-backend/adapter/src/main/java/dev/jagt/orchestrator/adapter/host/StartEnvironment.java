package dev.jagt.orchestrator.adapter.host;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.With;
import org.jspecify.annotations.Nullable;

/**
 * The environment one child process starts with: the host's own, less what the child must not
 * inherit, plus what it must see. The only class that builds a process or touches its environment.
 */
public record StartEnvironment(
    @With @Nullable Path workingDir, Map<String, String> variables, List<String> droppedPrefixes) {

  public static StartEnvironment defaults() {
    return new StartEnvironment(null, Map.of(), List.of());
  }

  /** Each variable overrides an inherited one and an earlier one of this start. */
  public StartEnvironment with(Map<String, String> more) {
    Map<String, String> merged = new HashMap<>(variables);
    merged.putAll(more);
    return new StartEnvironment(workingDir, Map.copyOf(merged), droppedPrefixes);
  }

  public StartEnvironment with(String name, String value) {
    return with(Map.of(name, value));
  }

  /** A variable whose name starts with one of the prefixes is not inherited. */
  public StartEnvironment without(String... prefixes) {
    List<String> dropped = new ArrayList<>(droppedPrefixes);
    dropped.addAll(List.of(prefixes));
    return new StartEnvironment(workingDir, variables, List.copyOf(dropped));
  }

  /** A working directory is also the child's PWD: one set on the JVM side leaves it stale. */
  public ProcessBuilder builder(List<String> command) {
    ProcessBuilder builder = new ProcessBuilder(command);
    Map<String, String> environment = builder.environment();
    environment.keySet().removeIf(name -> droppedPrefixes.stream().anyMatch(name::startsWith));
    if (workingDir != null) {
      builder.directory(workingDir.toFile());
      environment.put("PWD", workingDir.toAbsolutePath().toString());
    }
    environment.putAll(variables);
    return builder;
  }
}
