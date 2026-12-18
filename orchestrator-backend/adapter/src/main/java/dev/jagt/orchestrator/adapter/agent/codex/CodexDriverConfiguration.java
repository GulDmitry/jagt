package dev.jagt.orchestrator.adapter.agent.codex;

import dev.jagt.orchestrator.adapter.agent.CodexCredentials;
import dev.jagt.orchestrator.adapter.agent.CodexSubscriptionUsage;
import dev.jagt.orchestrator.adapter.agent.McpEndpoint;
import dev.jagt.orchestrator.adapter.agent.RunningDriver;
import dev.jagt.orchestrator.adapter.agent.UsageEndpoint;
import dev.jagt.orchestrator.adapter.agent.log.CodexSessionLog;
import dev.jagt.orchestrator.adapter.agent.log.UnpricedModels;
import dev.jagt.orchestrator.adapter.agent.role.NoAgentScreen;
import dev.jagt.orchestrator.adapter.agent.role.NoAgentWords;
import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.agent.CliDriver;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.port.host.HostMachine;
import java.time.Clock;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Codex as a CLI a rung may name, and the running one when {@code agent.cli} says so. */
@Configuration(proxyBeanMethods = false)
class CodexDriverConfiguration {

  @Bean
  CodexUsage codexUsage(UsageEndpoint usageEndpoint, HostMachine host, Clock clock) {
    return new CodexUsage(
        new CodexSubscriptionUsage(new CodexCredentials(host), usageEndpoint, clock));
  }

  @Bean
  CliDriver codexDriver(
      SessionBrief brief,
      CodexProperties codex,
      McpEndpoint mcp,
      OrchestratorPaths paths,
      UnpricedModels unpriced,
      CodexUsage usage) {
    return new CliDriver(
        new CodexAgentRuntime(paths),
        new CodexLaunch(brief, codex),
        new CodexProvisioning(mcp),
        new SharedKnowledgeFiles(),
        new NoAgentScreen(),
        new CodexTranscript(),
        new NoAgentWords(),
        new CliDriver.Spend(new CodexSessionLog(unpriced), Optional.of(usage.reader())));
  }

  @Bean
  @ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "codex")
  RunningDriver runningCodex(@Qualifier("codexDriver") CliDriver driver) {
    return new RunningDriver(driver);
  }

  record CodexUsage(SubscriptionUsage reader) {}
}
