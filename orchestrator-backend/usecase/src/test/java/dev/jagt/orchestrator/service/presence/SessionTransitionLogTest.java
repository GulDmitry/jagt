package dev.jagt.orchestrator.service.presence;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class SessionTransitionLogTest {

  @Test
  void logsOnceWhenSessionsWindowGoesFromRunningToMissing() {
    try (FakeLogCapture log = new FakeLogCapture(SessionTransitionLog.class)) {
      try (var context = new AnnotationConfigApplicationContext()) {
        context.registerBean(SessionTransitionLog.class);
        context.refresh();
        TaskState running =
            TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
                .build()
                .withWork(w ->
                    w.withSession(
                        Session.defaults()
                            .withWindow(
                                new Session.Window(Session.Window.State.RUNNING, 1_000, 0))));
        TaskState missing =
            running.withWork(w ->
                w.withSession(
                    running
                        .work()
                        .session()
                        .withWindow(new Session.Window(Session.Window.State.MISSING, 2_000, 0))));

        context.publishEvent(new StateWritten(Map.of("ABC-1", running), Map.of("ABC-1", missing)));

        assertThat(log.events())
            .filteredOn(event -> "session window changed".equals(event.getMessage()))
            .hasSize(1)
            .flatExtracting(ILoggingEvent::getKeyValuePairs)
            .extracting(pair -> pair.key + "=" + pair.value)
            .containsExactly("task=ABC-1", "from=RUNNING", "to=MISSING");
      }
    }
  }

  @Test
  void logsSessionGoneWithItsCauseWhenAliveSessionEnds() {
    try (FakeLogCapture log = new FakeLogCapture(SessionTransitionLog.class)) {
      try (var context = new AnnotationConfigApplicationContext()) {
        context.registerBean(SessionTransitionLog.class);
        context.refresh();
        TaskState alive = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();
        TaskState gone =
            alive.withWork(w ->
                w.withSession(
                    alive
                        .work()
                        .session()
                        .withHalt(
                            new Session.Halt(Session.Halt.Kind.GONE, 2_000, "window closed"))));

        context.publishEvent(new StateWritten(Map.of("ABC-1", alive), Map.of("ABC-1", gone)));

        assertThat(log.events())
            .filteredOn(event -> "session gone".equals(event.getMessage()))
            .hasSize(1)
            .flatExtracting(ILoggingEvent::getKeyValuePairs)
            .extracting(pair -> pair.key + "=" + pair.value)
            .containsExactly("task=ABC-1", "cause=window closed");
      }
    }
  }

  @Test
  void logsNothingWhereSessionWasGoneAlready() {
    try (FakeLogCapture log = new FakeLogCapture(SessionTransitionLog.class)) {
      try (var context = new AnnotationConfigApplicationContext()) {
        context.registerBean(SessionTransitionLog.class);
        context.refresh();
        TaskState before =
            TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
                .build()
                .withWork(w ->
                    w.withSession(
                        Session.defaults()
                            .withHalt(new Session.Halt(Session.Halt.Kind.GONE, 1_000, "a"))));
        TaskState after =
            before.withWork(w ->
                w.withSession(
                    before
                        .work()
                        .session()
                        .withHalt(new Session.Halt(Session.Halt.Kind.GONE, 2_000, "b"))));

        context.publishEvent(new StateWritten(Map.of("ABC-1", before), Map.of("ABC-1", after)));

        assertThat(log.events())
            .filteredOn(event -> "session gone".equals(event.getMessage()))
            .isEmpty();
      }
    }
  }
}
