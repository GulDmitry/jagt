package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;

/**
 * {@code newTask} is work the decision would open as a task of its own, blank where none. {@code
 * press} is the move the decision is, or words.
 */
public record PanelDecision(String text, String newTask, Press press) implements QuestionAnswer {}
