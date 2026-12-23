package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.service.report.reply.AllowedReplies;
import dev.jagt.orchestrator.service.report.reply.RefusedReplies;
import org.springframework.stereotype.Component;

@Component
public record ReportFollowUps(
    AllowedReplies replies,
    RefusedReplies refused,
    ReportEffects effects,
    ProtectedHandBack protectedPaths) {}
