package dev.jagt.orchestrator.service.report;

import org.springframework.stereotype.Component;

@Component
public record ReportFollowUps(
    ReplyDoor door, ReportEffects effects, ProtectedHandBack protectedPaths) {}
