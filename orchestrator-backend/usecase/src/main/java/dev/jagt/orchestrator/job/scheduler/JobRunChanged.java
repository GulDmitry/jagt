package dev.jagt.orchestrator.job.scheduler;

/**
 * Published when a job's run starts and when it ends: what {@link JobScheduler#statuses} says
 * changed.
 */
public record JobRunChanged(String job) {}
