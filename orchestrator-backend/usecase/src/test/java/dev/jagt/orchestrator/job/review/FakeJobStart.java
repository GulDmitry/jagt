package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.task.TaskStatus;

public record FakeJobStart(TaskStatus polling, long ageMinutes, TaskStatus waiting) {}
