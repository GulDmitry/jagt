package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.adapter.herdr.HerdrWorkspaceViewModel;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HerdrTaskWindowsStateTest {

  private final HerdrWorldModel world = new HerdrWorldModel();
  private final HerdrWorkspaceViewModel view =
      new HerdrWorkspaceViewModel(world.getHerdr().getLayout());

  HerdrTaskWindowsStateTest() throws IOException {}

  @Test
  @Tag("scenario:session-host/a-task-s-state-is-reported")
  void paneHoldsStatusAndMoveOfItsTask() {
    var windows = world.getTaskWindows();
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    windows.reportTaskState("jagt", "ABC-1", "In progress", "agent");

    assertThat(view.tokensOf("jagt", "ABC-1"))
        .containsEntry("jagt_status", "In progress")
        .containsEntry("jagt_move", "agent");
  }

  @Test
  @Tag("scenario:session-host/a-task-s-state-is-reported")
  void paneOfTheOtherTaskKeepsItsOwnState() {
    var windows = world.getTaskWindows();
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
    windows.openTaskWindow(
        "jagt", "agents", "ABC-2", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    windows.reportTaskState("jagt", "ABC-1", "In progress", "agent");
    windows.reportTaskState("jagt", "ABC-2", "Review pending", "you");

    assertThat(view.tokensOf("jagt", "ABC-1")).containsEntry("jagt_move", "agent");
    assertThat(view.tokensOf("jagt", "ABC-2")).containsEntry("jagt_move", "you");
  }

  @Test
  @Tag("scenario:session-host/a-task-has-no-window")
  void sendsNothingWhenTheTaskHasNoWindow() {
    try (FakeLogCapture log = new FakeLogCapture(HerdrTaskWindows.class)) {
      world.getTaskWindows().reportTaskState("jagt", "ABC-1", "In progress", "agent");

      assertThat(world.getHerdr().requests())
          .noneMatch(request -> "pane.report_metadata".equals(request.method()));
      assertThat(log.events()).isEmpty();
    }
  }

  @Test
  @Tag("scenario:session-host/herdr-refuses-a-state-report")
  void warnsAndGoesOnWhenHerdrRefusesTheReport() {
    var windows = world.getTaskWindows();
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
    world.getHerdr().refusing("pane.report_metadata", "pane_not_found");

    try (FakeLogCapture log = new FakeLogCapture(HerdrTaskWindows.class)) {
      windows.reportTaskState("jagt", "ABC-1", "In progress", "agent");

      assertThat(log.events())
          .anyMatch(event ->
              "task state report failed".equals(event.getMessage())
                  && event.getLevel().equals(Level.WARN));
    }
  }
}
