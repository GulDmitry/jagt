package dev.jagt.orchestrator.config.outside;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * One custom job as written: {@code cron} is Spring's, read in UTC; {@code prompt} a file resolved
 * from the folder of {@code jagt.yml}; {@code tools} the MCP tools the call may use, the human's
 * list, unchecked.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CustomJobConfig(
    @Nullable String id,
    @Nullable String cron,
    @Nullable String prompt,
    @Nullable List<String> tools) {

  public String idOrBlank() {
    return id == null ? "" : id.strip();
  }

  public String cronOrBlank() {
    return cron == null ? "" : cron.strip();
  }

  public List<String> toolsOrNone() {
    return tools == null ? List.of() : tools;
  }

  public String promptOrBlank() {
    return prompt == null ? "" : prompt.strip();
  }
}
