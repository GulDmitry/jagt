package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;

/** One role's answer. */
public record RoleRead(String role, Judgement judgement) {}
