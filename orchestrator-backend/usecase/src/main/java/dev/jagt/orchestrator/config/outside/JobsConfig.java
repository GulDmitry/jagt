package dev.jagt.orchestrator.config.outside;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** The {@code jobs} section of {@code jagt.yml}: the jobs the human declares. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record JobsConfig(@Nullable List<CustomJobConfig> custom) {

  public static JobsConfig defaults() {
    return new JobsConfig(null);
  }

  public List<CustomJobConfig> customOrNone() {
    return custom == null ? List.of() : custom;
  }
}
