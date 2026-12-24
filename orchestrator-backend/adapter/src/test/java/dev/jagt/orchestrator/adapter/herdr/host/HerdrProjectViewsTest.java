package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import dev.jagt.orchestrator.adapter.herdr.HerdrWorkspaceViewModel;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HerdrProjectViewsTest {

  private final HerdrWorldModel world = new HerdrWorldModel();
  private final HerdrWorkspaceViewModel view =
      new HerdrWorkspaceViewModel(world.getHerdr().getLayout());

  HerdrProjectViewsTest() throws IOException {}

  @Test
  @Tag("scenario:session-host/two-projects-each-run-a-task")
  void eachProjectWorkspaceHoldsOnlyItsOwnTaskWhileTheSessionHoldsBoth() {
    var windows = world.getTaskWindows();
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
    windows.groupTaskWindow("jagt", "ABC-1", "alpha");
    windows.openTaskWindow(
        "jagt", "agents", "XYZ-2", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
    windows.groupTaskWindow("jagt", "XYZ-2", "beta");

    assertThat(view.tabLabelsIn("jagt")).contains("ABC-1", "XYZ-2");
    assertThat(view.tabLabelsIn("project alpha")).containsExactly("ABC-1");
    assertThat(view.tabLabelsIn("project beta")).containsExactly("XYZ-2");
  }

  @Test
  @Tag("scenario:session-host/two-projects-each-run-a-task")
  void mirrorTabAttachesToTheTerminalOfItsTask() {
    var windows = world.getTaskWindows();
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
    windows.groupTaskWindow("jagt", "ABC-1", "alpha");

    assertThat(view.screenOf("project alpha", "ABC-1"))
        .contains("terminal", "attach", "term_w1:p2");
  }

  @Test
  @Tag("scenario:session-host/a-project-s-tasks-end")
  void projectWorkspaceKeepsTheTasksLeftWhenOneEnds() {
    var windows = world.getTaskWindows();
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
    windows.groupTaskWindow("jagt", "ABC-1", "alpha");
    windows.openTaskWindow(
        "jagt", "agents", "ABC-3", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
    windows.groupTaskWindow("jagt", "ABC-3", "alpha");

    windows.killTaskWindows("jagt", "ABC-1");

    assertThat(view.tabLabelsIn("project alpha")).containsExactly("ABC-3");
  }

  @Test
  @Tag("scenario:session-host/a-project-s-tasks-end")
  void projectWorkspaceClosesWithItsLastTaskAndLeavesTheOtherProject() {
    var windows = world.getTaskWindows();
    windows.openTaskWindow(
        "jagt", "agents", "ABC-3", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
    windows.groupTaskWindow("jagt", "ABC-3", "alpha");
    windows.openTaskWindow(
        "jagt", "agents", "XYZ-2", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
    windows.groupTaskWindow("jagt", "XYZ-2", "beta");

    windows.killTaskWindows("jagt", "ABC-3");

    assertThat(view.workspaceLabels()).contains("project beta").doesNotContain("project alpha");
  }

  @Test
  @Tag("scenario:session-host/herdr-refuses-a-mirror")
  void taskKeepsRunningWithoutProjectWorkspaceWhenHerdrRefusesTheMirror() {
    var windows = world.getTaskWindows();
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
    world.getHerdr().refusing("pane.get", "pane_not_found");

    assertThatCode(() -> windows.groupTaskWindow("jagt", "ABC-1", "alpha"))
        .doesNotThrowAnyException();
    assertThat(view.workspaceLabels()).doesNotContain("project alpha");
  }

  @Test
  @Tag("scenario:session-host/a-task-starts-over")
  void restartedTaskHoldsOneMirrorTab() {
    var windows = world.getTaskWindows();
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
    windows.groupTaskWindow("jagt", "ABC-1", "alpha");
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
    windows.groupTaskWindow("jagt", "ABC-1", "alpha");

    assertThat(view.tabLabelsIn("project alpha")).containsExactly("ABC-1");
  }
}
