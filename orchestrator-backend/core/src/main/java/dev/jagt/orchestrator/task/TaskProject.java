package dev.jagt.orchestrator.task;

/** One repository of one task: the pair every read of its request and its pipeline is made for. */
public record TaskProject(String taskId, String project) {}
