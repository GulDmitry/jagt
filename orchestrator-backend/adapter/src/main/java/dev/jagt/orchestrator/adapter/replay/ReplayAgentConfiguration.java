package dev.jagt.orchestrator.adapter.replay;

import dev.jagt.orchestrator.adapter.agent.role.ScriptedTranscript;
import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.adapter.agent.role.UnwiredProvisioning;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Composes the replay driver: one bean per role it plays. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "replay")
class ReplayAgentConfiguration {

  @Bean
  ReplayLaunch replayLaunch(ReplaySessions sessions) {
    return new ReplayLaunch(sessions);
  }

  @Bean
  ScriptedTranscript replayTranscript() {
    return new ScriptedTranscript();
  }

  @Bean
  UnwiredProvisioning replayProvisioning() {
    return new UnwiredProvisioning();
  }

  @Bean
  SharedKnowledgeFiles replayFiles() {
    return new SharedKnowledgeFiles();
  }
}
