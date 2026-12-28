package dev.jagt.orchestrator.adapter.agent.log;

import dev.jagt.orchestrator.port.agent.SessionLog;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
class NoSessionLogConfiguration {

  @Bean
  @ConditionalOnMissingBean(SessionLog.class)
  NoSessionLog noSessionLog() {
    return new NoSessionLog();
  }
}
