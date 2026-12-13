package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.task.TaskStatus;

public record JobStartModel(TaskStatus polling, long ageMinutes, TaskStatus waiting) {}
