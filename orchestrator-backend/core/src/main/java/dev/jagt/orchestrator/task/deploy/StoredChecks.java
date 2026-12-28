package dev.jagt.orchestrator.task.deploy;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** The checks as a file holds them, until {@link #read} makes the one value. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record StoredChecks(
    @Nullable String pipelineStatus,
    // A file written before the reads were kept holds only whether the newest one failed.
    @Nullable List<ChecksUnread> checksUnread,
    @Nullable String checksTip,
    @Nullable String headTip,
    @Nullable List<InfraRetry> infraRetries,
    @Nullable String pipelineUrl,
    @Nullable List<String> unverified,
    @Nullable Integer unresolvedThreads) {

  public Checks read(@Nullable Boolean pipelineUnread) {
    return new Checks(
        pipelineStatus,
        unreadOf(checksUnread, pipelineUnread),
        checksTip,
        headTip,
        infraRetries == null ? List.of() : infraRetries,
        pipelineUrl,
        unverified == null ? List.of() : unverified,
        unresolvedThreads);
  }

  /** Flagged without a stamp, so it never counts toward a stop. */
  private static List<ChecksUnread> unreadOf(
      @Nullable List<ChecksUnread> stored, @Nullable Boolean flagged) {
    if (stored != null) {
      return stored;
    }
    return Boolean.TRUE.equals(flagged) ? List.of(new ChecksUnread(0, "")) : List.of();
  }
}
