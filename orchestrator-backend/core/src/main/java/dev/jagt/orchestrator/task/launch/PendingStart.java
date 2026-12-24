package dev.jagt.orchestrator.task.launch;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

/**
 * A start recorded before its first slow step. {@code key} is the item's own key where the request
 * names one that is a plain word, else a generated one; {@code startedAt} is epoch millis. {@code
 * waitingFor} is why a start jagt holds back waits, null for one a stop interrupted.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PendingStart(
    String key,
    LaunchRequest request,
    long startedAt,
    Placement placement,
    @Nullable String waitingFor) {

  @JsonIgnore
  public boolean waiting() {
    return waitingFor != null;
  }

  public enum Placement {
    PLACED,
    UNPLACED
  }
}
