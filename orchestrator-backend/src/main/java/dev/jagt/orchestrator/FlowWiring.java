package dev.jagt.orchestrator;

import dev.jagt.orchestrator.capability.stop.DeployLiftsStop;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.DeployReports;
import dev.jagt.orchestrator.flow.FactSources;
import dev.jagt.orchestrator.flow.FlowEngine;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.flow.ReducingStore;
import dev.jagt.orchestrator.flow.ReportRules;
import dev.jagt.orchestrator.flow.ReportWrites;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.capability.Capabilities;
import dev.jagt.orchestrator.flow.capability.CapabilityInterceptor;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.CurrentOrigin;
import dev.jagt.orchestrator.port.GitDistrust;
import dev.jagt.orchestrator.port.MergedRefresh;
import dev.jagt.orchestrator.port.codehost.RequestlessShip;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.UnansweredFindings;
import dev.jagt.orchestrator.service.reach.UnclassifiedMoves;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.service.stop.StopLifts;
import dev.jagt.orchestrator.service.stop.TaskStops;
import java.time.Clock;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@Slf4j
public class FlowWiring {

  @Bean
  public TaskChart taskChart(InstalledRoles roles) {
    return new TaskChart(roles.composition());
  }

  @Bean
  public FlowRules flowRules(TaskChart chart) {
    return new FlowRules(chart);
  }

  @Bean
  public Checkers checkers(TaskChart chart) {
    return new Checkers(chart);
  }

  @Bean
  public TaskReducer taskReducer(TaskChart chart, UnclassifiedMoves unclassified) {
    return new TaskReducer(
        chart,
        stale ->
            log.atInfo()
                .setMessage("read dropped stale")
                .addKeyValue("alias", stale.alias())
                .addKeyValue("kind", stale.kind())
                .addKeyValue("from", stale.readAt())
                .addKeyValue("to", stale.current())
                .log(),
        unclassified);
  }

  @Bean
  public Capabilities capabilities(
      List<TaskCapability> declared, List<CapabilityInterceptor> around) {
    Capabilities capabilities = new Capabilities(declared, around);
    capabilities
        .takeovers()
        .forEach(takeover ->
            log.atInfo()
                .setMessage("capability takes over")
                .addKeyValue("takeover", takeover)
                .log());
    return capabilities;
  }

  @Bean
  public CapabilityInterceptor deployLiftsStop(TaskStops stops, StopLifts lifts) {
    return new DeployLiftsStop(stops, lifts);
  }

  @Bean
  public FactSources factSources(
      AgentPresence agents,
      RequestlessShip requestless,
      GitDistrust trust,
      MergedRefresh merged,
      CurrentOrigin origin,
      UnansweredFindings findings,
      ConfigService config) {
    return new FactSources(
        agents,
        requestless,
        trust,
        merged,
        origin,
        findings::awaiting,
        () -> config.load().deploy().requireApprovalOrDefault());
  }

  @Bean
  public FlowEngine flowEngine(
      ReducingStore tasks,
      Capabilities capabilities,
      FactSources sources,
      Clock clock,
      FlowRules rules) {
    return new FlowEngine(tasks, capabilities, sources, clock, rules);
  }

  @Bean
  public ReportRules reportRules(TaskChart chart) {
    return new ReportRules(chart);
  }

  @Bean
  public ReportWrites reportWrites(Clock clock, Checkers checkers) {
    return new ReportWrites(clock, checkers);
  }

  @Bean
  public FlowReports flowReports(
      ReducingStore tasks, Checkers checkers, ReportRules rules, ReportWrites writes) {
    return new FlowReports(tasks, checkers, rules, writes);
  }

  @Bean
  public StandingClaims standingClaims(ReducingStore tasks, Clock clock, FlowReports reports) {
    return new StandingClaims(tasks, clock, reports);
  }

  @Bean
  public DeployReports deployReports(ReducingStore tasks, Clock clock) {
    return new DeployReports(tasks, clock);
  }

  @Bean
  public Reconciliations reconciliations(ReducingStore tasks, Clock clock) {
    return new Reconciliations(tasks, clock);
  }
}
