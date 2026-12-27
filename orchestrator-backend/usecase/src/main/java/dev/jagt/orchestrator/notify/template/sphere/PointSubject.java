package dev.jagt.orchestrator.notify.template.sphere;

import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;

/** What a placeholder is read about: the notification and the task it names, when it names one. */
public record PointSubject(Optional<TaskState> task, Notification sent) {}
