package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.adapter.agent.role.ScriptedTranscript;
import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.adapter.agent.role.UnwiredProvisioning;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Composes the stub driver: one bean per role it plays. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "stub")
class StubAgentConfiguration {

  @Bean
  StubLaunch stubLaunch(StubAgentProperties stub) {
    return new StubLaunch(stub);
  }

  @Bean
  ScriptedTranscript stubTranscript() {
    return new ScriptedTranscript();
  }

  @Bean
  UnwiredProvisioning stubProvisioning() {
    return new UnwiredProvisioning();
  }

  @Bean
  SharedKnowledgeFiles stubFiles() {
    return new SharedKnowledgeFiles();
  }
}
