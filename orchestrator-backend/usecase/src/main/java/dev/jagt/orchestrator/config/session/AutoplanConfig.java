package dev.jagt.orchestrator.config.session;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AutoplanConfig(@Nullable Boolean enabled, @Nullable Integer files) {

  public static AutoplanConfig defaults() {
    return new AutoplanConfig(null, null);
  }

  public boolean enabledOrDefault() {
    return enabled != null && enabled;
  }

  public int filesOrDefault() {
    return files == null ? 30 : files;
  }
}
