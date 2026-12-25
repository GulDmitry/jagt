package dev.jagt.orchestrator.eval;

/** The status, outcome and message a session reported, each as it wrote it. */
public record SessionReport(String status, String outcome, String message) {}
