package dev.jagt.orchestrator.service.session;

import dev.jagt.orchestrator.port.agent.CliDriver;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.service.reach.SessionVet;
import java.time.Clock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Builds the roles of the running CLI, the drivers of every CLI a rung may name and the gate every
 * session start crosses.
 */
@Configuration(proxyBeanMethods = false)
class SessionRolesWiring {

  @Bean
  AgentRoles agentRoles(
      AgentLaunch launch,
      AgentProvisioning provisioning,
      AgentFiles files,
      AgentScreen screen,
      AgentTranscript transcript) {
    return new AgentRoles(launch, provisioning, files, screen, transcript);
  }

  @Bean
  StartGate startGate(SessionVet credentials, ConfigService config, HostMachine host, Clock clock) {
    return new StartGate(credentials, config, host, clock);
  }

  @Bean
  CliDrivers cliDrivers(ObjectProvider<CliDriver> drivers) {
    return new CliDrivers(drivers.orderedStream().toList());
  }
}
