package dev.jagt.orchestrator.task.session;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.HumanWait;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** The work as a file holds it, until {@link #read} makes the one value. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record StoredWork(
    @Nullable Session session,
    @Nullable Turn turn,
    @Nullable List<HumanWait> waits,
    @Nullable TaskStop stop,
    @Nullable String repoRequest,
    @Nullable Deployment deployment,
    @Nullable Map<String, RoleRecord> roles,
    @Nullable Master master) {

  /**
   * A silence and a stop an older file held elsewhere come in as {@code legacySilentSince} and
   * {@code legacyStop}; the current key wins.
   */
  public Work read(@Nullable Long legacySilentSince, @Nullable TaskStop legacyStop) {
    return new Work(
        Session.migrated(session, legacySilentSince),
        turn,
        waits == null ? List.of() : waits,
        stop != null ? stop : legacyStop,
        repoRequest,
        deployment,
        roles == null ? Map.of() : roles,
        master);
  }
}
