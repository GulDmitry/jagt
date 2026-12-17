package dev.jagt.orchestrator.adapter.agent.opencode;

import dev.jagt.orchestrator.adapter.agent.McpEndpoint;
import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Composes the OpenCode driver: one bean per role it plays. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "opencode")
class OpenCodeAgentConfiguration {

  @Bean
  OpenCodeLaunch openCodeLaunch(SessionBrief brief, OpenCodeProperties opencode) {
    return new OpenCodeLaunch(brief, opencode);
  }

  @Bean
  OpenCodeProvisioning openCodeProvisioning(OpenCodeProperties opencode, McpEndpoint mcp) {
    return new OpenCodeProvisioning(opencode, mcp);
  }

  @Bean
  SharedKnowledgeFiles openCodeFiles() {
    return new SharedKnowledgeFiles();
  }
}
