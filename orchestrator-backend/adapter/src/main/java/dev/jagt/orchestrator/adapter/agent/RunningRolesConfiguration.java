package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.SessionLog;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import dev.jagt.orchestrator.port.host.StartupCheck;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;

/** The roles of the running CLI are its driver's own, so each is built once. */
@AutoConfiguration(
    beforeName = {
      "dev.jagt.orchestrator.adapter.agent.log.NoSessionLogConfiguration",
      "dev.jagt.orchestrator.adapter.agent.role.NoAgentRolesConfiguration"
    })
@ConditionalOnBean(RunningDriver.class)
class RunningRolesConfiguration {

  @Bean
  AgentRuntime runningRuntime(RunningDriver running) {
    return running.driver().identity();
  }

  @Bean
  @Nullable StartupCheck runningCheck(RunningDriver running) {
    return running.driver().identity() instanceof StartupCheck check ? check : null;
  }

  @Bean
  @Nullable SubscriptionUsage runningUsage(RunningDriver running) {
    return running.driver().usage().orElse(null);
  }

  @Bean
  AgentLaunch runningLaunch(RunningDriver running) {
    return running.driver().launch();
  }

  @Bean
  AgentProvisioning runningProvisioning(RunningDriver running) {
    return running.driver().provisioning();
  }

  @Bean
  AgentFiles runningFiles(RunningDriver running) {
    return running.driver().files();
  }

  @Bean
  AgentScreen runningScreen(RunningDriver running) {
    return running.driver().screen();
  }

  @Bean
  AgentTranscript runningTranscript(RunningDriver running) {
    return running.driver().transcript();
  }

  @Bean
  AgentWords runningWords(RunningDriver running) {
    return running.driver().words();
  }

  @Bean
  SessionLog runningLog(RunningDriver running) {
    return running.driver().log();
  }
}
