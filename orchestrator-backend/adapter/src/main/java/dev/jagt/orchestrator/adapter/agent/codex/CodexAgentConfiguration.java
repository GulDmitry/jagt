package dev.jagt.orchestrator.adapter.agent.codex;

import dev.jagt.orchestrator.adapter.agent.McpEndpoint;
import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Composes the Codex driver: one bean per role it plays. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "codex")
class CodexAgentConfiguration {

  @Bean
  CodexLaunch codexLaunch(SessionBrief brief, CodexProperties codex) {
    return new CodexLaunch(brief, codex);
  }

  @Bean
  CodexProvisioning codexProvisioning(McpEndpoint mcp) {
    return new CodexProvisioning(mcp);
  }

  @Bean
  CodexTranscript codexTranscript() {
    return new CodexTranscript();
  }

  @Bean
  SharedKnowledgeFiles codexFiles() {
    return new SharedKnowledgeFiles();
  }
}
