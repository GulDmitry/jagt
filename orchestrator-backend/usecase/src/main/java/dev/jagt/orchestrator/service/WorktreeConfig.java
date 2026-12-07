package dev.jagt.orchestrator.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record WorktreeConfig(@Nullable List<String> copyGlobs) {

  public static WorktreeConfig defaults() {
    return new WorktreeConfig(null);
  }

  /** Glob patterns relative to the repository root. */
  public List<String> copyGlobsOrDefault() {
    return copyGlobs == null || copyGlobs.isEmpty() ? List.of("**/.env") : copyGlobs;
  }
}
