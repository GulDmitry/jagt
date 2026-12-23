package dev.jagt.orchestrator.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ArchiveConfig(@Nullable Integer maxMegabytes, @Nullable Integer retentionDays) {

  public static ArchiveConfig defaults() {
    return new ArchiveConfig(null, null);
  }

  public long maxBytesOrDefault() {
    return (maxMegabytes == null ? 20L : maxMegabytes) * 1024 * 1024;
  }

  public boolean retains() {
    return retentionDays != null;
  }

  /** Zero where nothing is retained. */
  public int retentionDaysOrZero() {
    return retentionDays == null ? 0 : retentionDays;
  }
}
