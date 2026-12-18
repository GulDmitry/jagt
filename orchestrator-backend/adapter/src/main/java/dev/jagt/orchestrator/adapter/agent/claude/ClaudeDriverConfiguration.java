package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.adapter.agent.ClaudeContext;
import dev.jagt.orchestrator.adapter.agent.ClaudeCredentials;
import dev.jagt.orchestrator.adapter.agent.ClaudeEndpoints;
import dev.jagt.orchestrator.adapter.agent.ClaudeKeychain;
import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.adapter.agent.ClaudeSubscriptionUsage;
import dev.jagt.orchestrator.adapter.agent.RunningDriver;
import dev.jagt.orchestrator.adapter.agent.UsageEndpoint;
import dev.jagt.orchestrator.adapter.agent.log.ClaudeSessionLog;
import dev.jagt.orchestrator.adapter.agent.log.UnpricedModels;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.agent.CliDriver;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.port.host.HostMachine;
import java.time.Clock;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Claude as a CLI a rung may name, and the running one when {@code agent.cli} says so. */
@Configuration(proxyBeanMethods = false)
class ClaudeDriverConfiguration {

  @Bean
  ClaudeUsage claudeUsage(
      UsageEndpoint usageEndpoint,
      Optional<ClaudeKeychain> keychain,
      HostMachine host,
      Clock clock) {
    return new ClaudeUsage(
        new ClaudeSubscriptionUsage(new ClaudeCredentials(keychain, host), usageEndpoint, clock));
  }

  @Bean
  CliDriver claudeDriver(
      SessionBrief brief,
      ClaudeProperties claude,
      ClaudeEndpoints endpoints,
      Clock clock,
      HostMachine host,
      UnpricedModels unpriced,
      ClaudeUsage usage) {
    ClaudeContext context = new ClaudeContext(brief, claude, endpoints, clock, host);
    ClaudeTranscript transcript = new ClaudeTranscript(context);
    ClaudeFiles files = new ClaudeFiles();
    return new CliDriver(
        new ClaudeAgentRuntime(),
        new ClaudeLaunch(context, transcript),
        new ClaudeProvisioning(context, files),
        files,
        new ClaudeScreen(),
        transcript,
        new ClaudeWords(),
        new CliDriver.Spend(new ClaudeSessionLog(unpriced), Optional.of(usage.reader())));
  }

  @Bean
  @ConditionalOnProperty(
      name = "orchestrator.agent.cli",
      havingValue = "claude",
      matchIfMissing = true)
  RunningDriver runningClaude(@Qualifier("claudeDriver") CliDriver driver) {
    return new RunningDriver(driver);
  }

  record ClaudeUsage(SubscriptionUsage reader) {}
}
