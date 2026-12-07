package dev.jagt.orchestrator.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ArchiveConfig(@Nullable Integer maxMegabytes) {

  public static ArchiveConfig defaults() {
    return new ArchiveConfig(null);
  }

  public long maxBytesOrDefault() {
    return (maxMegabytes == null ? 20L : maxMegabytes) * 1024 * 1024;
  }
}
