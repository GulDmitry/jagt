package dev.jagt.orchestrator.adapter.agent.opencode;

import dev.jagt.orchestrator.adapter.agent.McpEndpoint;
import dev.jagt.orchestrator.adapter.agent.RunningDriver;
import dev.jagt.orchestrator.adapter.agent.log.NoSessionLog;
import dev.jagt.orchestrator.adapter.agent.role.NoAgentScreen;
import dev.jagt.orchestrator.adapter.agent.role.NoAgentTranscript;
import dev.jagt.orchestrator.adapter.agent.role.NoAgentWords;
import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.agent.CliDriver;
import dev.jagt.orchestrator.service.ConfigService;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** OpenCode as a CLI a rung may name, and the running one when {@code agent.cli} says so. */
@Configuration(proxyBeanMethods = false)
class OpenCodeDriverConfiguration {

  @Bean
  CliDriver openCodeDriver(
      SessionBrief brief,
      OpenCodeProperties opencode,
      McpEndpoint mcp,
      ObjectProvider<ConfigService> config) {
    return new CliDriver(
        new OpenCodeAgentRuntime(config::getObject),
        new OpenCodeLaunch(brief, opencode),
        new OpenCodeProvisioning(opencode, mcp),
        new SharedKnowledgeFiles(),
        new NoAgentScreen(),
        new NoAgentTranscript(),
        new NoAgentWords(),
        new CliDriver.Spend(new NoSessionLog(), Optional.empty()));
  }

  @Bean
  @ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "opencode")
  RunningDriver runningOpenCode(@Qualifier("openCodeDriver") CliDriver driver) {
    return new RunningDriver(driver);
  }
}
