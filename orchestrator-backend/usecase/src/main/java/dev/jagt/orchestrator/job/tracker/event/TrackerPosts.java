package dev.jagt.orchestrator.job.tracker.event;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import dev.jagt.orchestrator.task.ticket.TrackerEventWrite;
import dev.jagt.orchestrator.task.ticket.TrackerPost;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Keeps each event's write once per task: the record on the task, drafted or approved, is the gate.
 * Nothing is sent where it is kept; {@link #sendDue} sends what is approved, and a write that did
 * not land returns to a draft a person can approve again.
 */
@Service
@RequiredArgsConstructor
public class TrackerPosts {

  private final StateService state;
  private final TrackerWriter writer;
  private final Queue<Unkept> unkept = new ConcurrentLinkedQueue<>();

  /** Records the write unless the event has one; post mode records it approved. */
  public void keep(
      String taskId, TrackerEvent event, TrackerEventWrite.Mode mode, TrackerWrite write) {
    TrackerPost.State kept =
        mode == TrackerEventWrite.Mode.POST ? TrackerPost.State.APPROVED : TrackerPost.State.DRAFT;
    state.reduce(
        taskId,
        (reducer, task) ->
            task.ticket().hasPost(event)
                ? task
                : reducer.records().trackerPostKept(task, new TrackerPost(event, kept, write)));
  }

  /** A write no task is left to keep: sent at the next {@link #sendDue}, forgotten on a restart. */
  public void sendUnkept(String taskId, TrackerWrite write) {
    unkept.add(new Unkept(taskId, write));
  }

  public void sendDue() {
    for (Unkept next = unkept.poll(); next != null; next = unkept.poll()) {
      writer.write(next.taskId(), next.write());
    }
    state
        .tasks()
        .forEach((taskId, task) ->
            task.ticket().trackerPosts().stream()
                .filter(post -> post.state() == TrackerPost.State.APPROVED)
                .forEach(post -> send(taskId, post)));
  }

  private void send(String taskId, TrackerPost post) {
    TrackerPost.State after =
        writer.write(taskId, post.write()) ? TrackerPost.State.POSTED : TrackerPost.State.DRAFT;
    state.reduce(
        taskId, (reducer, task) -> reducer.records().trackerPostMoved(task, post.event(), after));
  }

  private record Unkept(String taskId, TrackerWrite write) {}
}
