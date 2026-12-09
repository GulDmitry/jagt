package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.adapter.agent.ClaudeContext;
import dev.jagt.orchestrator.adapter.agent.ClaudeEndpoints;
import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.role.SessionBrief;
import dev.jagt.orchestrator.port.host.HostMachine;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Composes the Claude driver: one bean per role, for the runtime that delegates to them. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(
    name = "orchestrator.agent.cli",
    havingValue = "claude",
    matchIfMissing = true)
class ClaudeAgentConfiguration {

  @Bean
  ClaudeContext claudeContext(
      SessionBrief brief,
      ClaudeProperties claude,
      ClaudeEndpoints endpoints,
      Clock clock,
      HostMachine host) {
    return new ClaudeContext(brief, claude, endpoints, clock, host);
  }

  @Bean
  ClaudeFiles claudeFiles() {
    return new ClaudeFiles();
  }

  @Bean
  ClaudeScreen claudeScreen() {
    return new ClaudeScreen();
  }

  @Bean
  ClaudeWords claudeWords() {
    return new ClaudeWords();
  }

  @Bean
  ClaudeTranscript claudeTranscript(ClaudeContext context) {
    return new ClaudeTranscript(context);
  }

  @Bean
  ClaudeLaunch claudeLaunch(ClaudeContext context, ClaudeTranscript transcript) {
    return new ClaudeLaunch(context, transcript);
  }

  @Bean
  ClaudeProvisioning claudeProvisioning(ClaudeContext context, ClaudeFiles files) {
    return new ClaudeProvisioning(context, files);
  }

  @Bean
  ClaudeSessionRoles claudeSessionRoles(
      ClaudeScreen screen, ClaudeTranscript transcript, ClaudeWords words) {
    return new ClaudeSessionRoles(screen, transcript, words);
  }
}
