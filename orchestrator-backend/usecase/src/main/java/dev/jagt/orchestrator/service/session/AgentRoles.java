package dev.jagt.orchestrator.service.session;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import org.springframework.stereotype.Component;

/** The roles of the agent a session is read and written through. */
@Component
public record AgentRoles(
    AgentLaunch launch,
    AgentProvisioning provisioning,
    AgentFiles files,
    AgentScreen screen,
    AgentTranscript transcript) {}
