package dev.jagt.orchestrator.task.plan;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.fasterxml.jackson.annotation.Nulls;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.usage.AgentSpend;
import dev.jagt.orchestrator.task.usage.Metered;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/**
 * What jagt holds back and meters on the task: the plan gate, the probes, the refusals, the spend.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
@Builder(toBuilder = true)
public record Holds(
    PlanGate planGate,
    // What the last plan submitted declared, each with its last result once VERIFYING ran it.
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<Probe> probes,
    // Switch name to the session's "yes — why" or "no — why"; empty until it judged one.
    @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, String> switches,
    // Null until first recorded.
    @Nullable GitTrust gitTrust,
    @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<RefusalKind, Integer> refusals,
    // The metered calls and what this task's own agent sessions have burned, and how far their log
    // has been read.
    @JsonUnwrapped Metered metered,
    // A plan of this task was approved: the next plan waiting is a later one.
    @JsonInclude(JsonInclude.Include.NON_DEFAULT) @JsonSetter(nulls = Nulls.AS_EMPTY)
        boolean planApproved,
    // The parts the last plan declared, each with its own progress; empty for a one-session task.
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<PartRun> parts) {

  public Holds {
    planGate = planGate == null ? PlanGate.OPEN : planGate;
    metered = metered == null ? Metered.NONE : metered;
    probes = probes == null ? List.of() : List.copyOf(probes);
    parts = parts == null ? List.of() : List.copyOf(parts);
    switches = switches == null ? Map.of() : Map.copyOf(switches);
    refusals = refusals == null ? Map.of() : Map.copyOf(refusals);
  }

  public TokenUsage usageOrNone() {
    return metered.usage() == null ? TokenUsage.NONE : metered.usage();
  }

  public AgentSpend agentSpendOrNone() {
    return metered.agentSpend() == null ? AgentSpend.NONE : metered.agentSpend();
  }

  /** Every token this task has cost, jagt's own reads and its agent's session alike. */
  public TokenUsage totalUsage() {
    return usageOrNone().plus(agentSpendOrNone().usageOrNone());
  }

  public boolean gitStateChanged() {
    return gitTrust != null && gitTrust.changed() != null;
  }

  public Holds refused(RefusalKind kind) {
    return refused(kind, 1);
  }

  public Holds refused(RefusalKind kind, int times) {
    Map<RefusalKind, Integer> counted = new EnumMap<>(RefusalKind.class);
    counted.putAll(refusals);
    counted.merge(kind, times, Integer::sum);
    return toBuilder().refusals(counted).build();
  }

  /**
   * What the session judged, merged over what it judged before: the last word on a switch stands.
   */
  public Holds judged(Map<String, String> judged) {
    if (judged.isEmpty()) {
      return this;
    }
    Map<String, String> merged = new TreeMap<>(switches);
    merged.putAll(judged);
    return toBuilder().switches(merged).build();
  }

  public Holds withPlanGate(PlanGate changed) {
    return toBuilder().planGate(changed).build();
  }

  public Holds withPlanApproved(boolean approved) {
    return toBuilder().planApproved(approved).build();
  }

  public Holds withProbes(List<Probe> changed) {
    return toBuilder().probes(changed).build();
  }

  public Holds withParts(List<PartRun> changed) {
    return toBuilder().parts(changed).build();
  }

  public Holds withGitTrust(GitTrust trust) {
    return toBuilder().gitTrust(trust).build();
  }

  public Holds withUsageAdded(TokenUsage added) {
    return toBuilder().metered(metered.plus(added)).build();
  }

  public Holds withAgentSpend(AgentSpend spend) {
    return toBuilder().metered(metered.withAgentSpend(spend)).build();
  }
}
