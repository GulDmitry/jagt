package dev.jagt.orchestrator.adapter.agent.role;

import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/** The blind role of a driver that lacks one; read after every driver's own roles. */
@AutoConfiguration
class NoAgentRolesConfiguration {

  @Bean
  @ConditionalOnMissingBean(AgentScreen.class)
  NoAgentScreen noAgentScreen() {
    return new NoAgentScreen();
  }

  @Bean
  @ConditionalOnMissingBean(AgentTranscript.class)
  NoAgentTranscript noAgentTranscript() {
    return new NoAgentTranscript();
  }

  @Bean
  @ConditionalOnMissingBean(AgentWords.class)
  NoAgentWords noAgentWords() {
    return new NoAgentWords();
  }
}
