package dev.jagt.orchestrator.adapter.agent.role;

import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

/** The blind role of a driver that lacks one; read after every driver's own roles. */
@Configuration(proxyBeanMethods = false)
@Order(Ordered.LOWEST_PRECEDENCE)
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
