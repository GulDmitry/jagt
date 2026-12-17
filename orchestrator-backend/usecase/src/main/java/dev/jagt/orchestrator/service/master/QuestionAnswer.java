package dev.jagt.orchestrator.service.master;

/** What a question came back with: a decision, or why none came. */
public sealed interface QuestionAnswer permits PanelDecision, PanelUndecided {}
