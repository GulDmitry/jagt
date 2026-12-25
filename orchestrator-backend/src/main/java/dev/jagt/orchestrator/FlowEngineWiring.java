package dev.jagt.orchestrator;

import dev.jagt.orchestrator.flow.ConfiguredReach;
import dev.jagt.orchestrator.flow.FactSources;
import dev.jagt.orchestrator.flow.FlowEngine;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.ReducingStore;
import dev.jagt.orchestrator.flow.capability.Capabilities;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.source.CurrentOrigin;
import dev.jagt.orchestrator.flow.source.MergedRefresh;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.GitDistrust;
import dev.jagt.orchestrator.port.codehost.RequestlessShip;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.round.UnansweredFindings;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FlowEngineWiring {

  @Bean
  public ConfiguredReach configuredReach(ConfigService config, DeployTargets deployTargets) {
    return task ->
        Facts.Reach.defaults()
            .withRequireApproval(config.load().deploy().requireApprovalOrDefault())
            .withUndeployable(deployTargets.undeployable(task));
  }

  @Bean
  public FactSources factSources(
      AgentPresence agents,
      RequestlessShip requestless,
      GitDistrust trust,
      MergedRefresh merged,
      CurrentOrigin origin,
      UnansweredFindings findings,
      ConfiguredReach configured) {
    return new FactSources(
        agents, requestless, trust, merged, origin, findings::awaiting, configured);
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
}
