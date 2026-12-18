package dev.jagt.orchestrator.service.session;

import dev.jagt.orchestrator.port.agent.CliDriver;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Builds the roles of the running CLI and the drivers of every CLI a rung may name. */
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
  CliDrivers cliDrivers(ObjectProvider<CliDriver> drivers) {
    return new CliDrivers(drivers.orderedStream().toList());
  }
}
