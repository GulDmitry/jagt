package dev.jagt.orchestrator.config.session;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.config.declared.SandboxConfig;
import dev.jagt.orchestrator.config.declared.WrittenDurations;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.protocol.plan.SwitchJudgements;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
@With
public record AgentConfig(
    @JsonUnwrapped Models selection,
    @JsonUnwrapped Cadence cadence,
    @Nullable SandboxConfig sandbox,
    @Nullable AutoplanConfig autoplan,
    @Nullable VisualizeConfig visualize,
    @Nullable DiagnoseConfig diagnose,
    @With(AccessLevel.NONE) @Nullable Boolean endIdleAtTurnEnd) {

  public static AgentConfig defaults() {
    return new AgentConfig(
        new Models(null, null, null),
        new Cadence(null, null, null, null, null, null, null, null),
        null,
        null,
        null,
        null,
        null);
  }

  public AgentConfig withModels(@Nullable List<String> names) {
    return withSelection(selection.withModels(names));
  }

  public AgentConfig withProbeSeconds(@Nullable Integer seconds) {
    return withCadence(cadence.withProbeSeconds(seconds));
  }

  public AgentConfig withCacheLifetime(@Nullable String lifetime) {
    return withCadence(cadence.withCacheLifetime(lifetime));
  }

  public AgentConfig withNotesEvery(@Nullable String every) {
    return withCadence(cadence.withNotesEvery(every));
  }

  /**
   * Idle for this long, a session's prompt cache is gone; zero means a session is never judged
   * cold.
   */
  public Duration cacheLifetimeOrDefault() {
    return duration(cadence.cacheLifetime(), Duration.ofHours(1));
  }

  public boolean endIdleAtTurnEndOrDefault() {
    return endIdleAtTurnEnd != null && endIdleAtTurnEnd;
  }

  /** A session whose last call held more context than this takes a prompt fresh; zero: never. */
  public int contextLimitOrDefault() {
    Integer written = cadence.contextLimit();
    return written == null ? 150_000 : written;
  }

  /** Fresh starts for the context limit one task may take before it stops; below one: ten. */
  public int freshStartCapOrDefault() {
    Integer written = cadence.freshStartCap();
    return written == null || written < 1 ? 10 : written;
  }

  /**
   * How stale task_notes.md may be at a turn end before the session is asked once to rewrite it;
   * zero: never.
   */
  public Duration notesEveryOrDefault() {
    return duration(cadence.notesEvery(), Duration.ofMinutes(30));
  }

  /** How long a nudge sits in a window's input before Enter is pressed again. */
  public Duration submitWaitOrDefault() {
    return duration(cadence.submitWait(), Duration.ofMillis(700));
  }

  /** How long a command runs with no sign before it is quiet; zero: never. */
  public Duration commandHangOrDefault() {
    return duration(cadence.commandHang(), Duration.ofHours(1));
  }

  /** How often a nudge looks again at a window whose input holds a line the human is typing. */
  public Duration draftPollOrDefault() {
    return duration(cadence.draftPoll(), Duration.ofSeconds(1));
  }

  private static Duration duration(@Nullable String written, Duration unset) {
    return written == null || written.isBlank() ? unset : WrittenDurations.parsed(written, unset);
  }

  /** Written names replace the agent CLI's own list whole; none written keeps it. */
  public List<String> modelsFor(AgentRuntime runtime) {
    List<String> written = selection.models();
    return written == null || written.isEmpty() ? runtime.models() : written;
  }

  /**
   * The rungs, lowest first, the written ladder, else the agent's own; the first is where a session
   * starts. The agent's own is none where it cannot be told a model.
   */
  public List<Rung> tiersFor(AgentRuntime runtime) {
    List<Rung> written = selection.tiers();
    if (written != null && !written.isEmpty()) {
      return written;
    }
    return modelsFor(runtime).isEmpty() ? List.of() : runtime.tiers();
  }

  /** A tracker type to the number, from one, of the rung its tasks start on. */
  public Map<String, Integer> routes() {
    Map<String, Integer> written = selection.routes();
    return written == null ? Map.of() : written;
  }

  /** The index of the rung a task of this type starts on; the first where none is routed. */
  public int startRungFor(@Nullable String type, int rungs) {
    Integer number = type == null ? null : routes().get(type);
    return number == null || number < 1 || number > rungs ? 0 : number - 1;
  }

  public AutoplanConfig autoplanOrDefault() {
    return autoplan == null ? AutoplanConfig.defaults() : autoplan;
  }

  public VisualizeConfig visualizeOrDefault() {
    return visualize == null ? VisualizeConfig.defaults() : visualize;
  }

  public DiagnoseConfig diagnoseOrDefault() {
    return diagnose == null ? DiagnoseConfig.defaults() : diagnose;
  }

  /** The switches a session judges that are on, in {@link SwitchJudgements#NAMES} order. */
  public List<String> switchesOn() {
    Map<String, Boolean> on =
        Map.of(
            "autoplan",
            autoplanOrDefault().enabledOrDefault(),
            "visualize",
            visualizeOrDefault().enabledOrDefault(),
            "diagnose",
            diagnoseOrDefault().enabledOrDefault());
    return SwitchJudgements.NAMES.stream().filter(on::get).toList();
  }

  public SandboxConfig sandboxOrDefault() {
    return sandbox == null ? SandboxConfig.defaults() : sandbox;
  }

  /**
   * How often every running session is looked at; the cadence for one whose harness reports
   * NOTHING.
   */
  public int probeSecondsOrDefault() {
    Integer written = cadence.probeSeconds();
    return written == null ? 600 : written;
  }

  @With
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Models(
      @Nullable List<String> models,
      @With(AccessLevel.NONE) @Nullable List<Rung> tiers,
      @With(AccessLevel.NONE) @Nullable Map<String, Integer> routes) {}

  @With
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Cadence(
      @Nullable Integer probeSeconds,
      @Nullable String cacheLifetime,
      @Nullable String notesEvery,
      @With(AccessLevel.NONE) @Nullable String submitWait,
      @With(AccessLevel.NONE) @Nullable String draftPoll,
      @With(AccessLevel.NONE) @Nullable String commandHang,
      @With(AccessLevel.NONE) @Nullable Integer contextLimit,
      @With(AccessLevel.NONE) @Nullable Integer freshStartCap) {}
}
