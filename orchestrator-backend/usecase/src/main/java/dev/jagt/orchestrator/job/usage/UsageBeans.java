package dev.jagt.orchestrator.job.usage;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(
    name = "orchestrator.usage-limits.enabled",
    havingValue = "true",
    matchIfMissing = true)
class UsageBeans {

  @Bean
  UsageAlerts usageAlerts(UsageLimitsProperties properties, MarkerPaths markers) {
    return new UsageAlerts(
        properties.thresholds(), properties.paidThresholds(), markers.usageAlerts());
  }
}
