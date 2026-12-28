package dev.jagt.orchestrator.task.deploy;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.jspecify.annotations.Nullable;

/**
 * The conflict a deploy target stands in, from the press that met it. {@code progress} is null
 * until its session is handed it, {@code movedAt} is when its worktree last changed, {@code asked}
 * the Master's one question about its stall, {@code told} the human's one banner, {@code hold} the
 * stop that kept its resolution from being deployed.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Conflict(
    Deployment.Cause cause,
    @JsonAlias("conflictSince") long since,
    @Nullable Progress progress,
    long movedAt,
    @Nullable Asked asked,
    @Nullable Told told,
    @Nullable Hold hold) {

  public static Conflict of(Deployment.Cause cause, long now) {
    return new Conflict(cause, now, null, now, null, null, null);
  }

  public boolean handed() {
    return progress != null;
  }

  /** Handed to its session and its worktree still holds unmerged paths. */
  public boolean unmerged() {
    return progress != null && progress.unmerged() > 0;
  }

  public Conflict seen(Progress now, long at) {
    return now.equals(progress) ? this : new Conflict(cause, since, now, at, asked, told, hold);
  }

  public boolean due(Duration after, long now) {
    return !stalled() && now - movedAt >= after.toMillis();
  }

  public boolean askedTheArbiter() {
    return asked != null;
  }

  public String reason(String worktree) {
    Progress seen = progress == null ? new Progress(0, 0, "") : progress;
    return seen.unmerged()
        + " paths unmerged, "
        + seen.staged()
        + " staged in "
        + worktree
        + ", unchanged since "
        + Instant.ofEpochMilli(movedAt).truncatedTo(ChronoUnit.MINUTES);
  }

  /**
   * Put to the Master as the session's question, the stall clock starting over from {@code now}.
   */
  public Conflict askedAt(long now) {
    return asked != null
        ? this
        : new Conflict(cause, since, progress, now, new Asked(now), told, hold);
  }

  public Conflict toldAt(long now, String reason) {
    return new Conflict(cause, since, progress, movedAt, asked, new Told(now, reason), hold);
  }

  /** Told, and nothing has moved in the worktree since. */
  public boolean stalled() {
    return told != null && movedAt <= told.at();
  }

  public Conflict heldBy(long stopAt) {
    return new Conflict(cause, since, progress, movedAt, asked, told, new Hold(stopAt));
  }

  public boolean isHeldBy(long stopAt) {
    return hold != null && hold.stopAt() == stopAt;
  }

  /** {@code digest} changes with any edit in the worktree, staged or not. */
  public record Progress(int unmerged, int staged, String digest) {}

  public record Asked(long at) {}

  public record Told(long at, String reason) {}

  public record Hold(long stopAt) {}
}
