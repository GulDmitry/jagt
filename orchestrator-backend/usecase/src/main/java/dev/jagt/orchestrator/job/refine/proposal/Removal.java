package dev.jagt.orchestrator.job.refine.proposal;

/**
 * An accepted class no item matched for the configured days: the request that fixed it is to be
 * undone.
 */
public record Removal(String key, String request) {}
