package dev.jagt.orchestrator.job.refine.change;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.refine.change.ReplayProof.Target;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.Processes.Result;
import dev.jagt.orchestrator.service.git.ReplayCheckouts;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReplayProofTest {

  private static final String BASE = "1111111122222222333333334444444455555555";
  private static final String REF = "aaaaaaaabbbbbbbbccccccccddddddddeeeeeeee";

  private final ReplayCheckouts checkouts = mock(ReplayCheckouts.class);
  private final ReplayProof proof = new ReplayProof(checkouts, new Layout(Path.of("/data"), null));
  private final ProjectConfig project = new ProjectConfig("/p", "origin/main", "dev", List.of());
  private final Target target = new Target("proj", project, BASE, REF);
  private final Replay replay = new Replay(List.of("run", "{test}"), 5);
  private final Map<String, String> files = Map.of("fitness.yml", "rows");

  @Test
  @Tag("scenario:refine-change/a-change-is-proven")
  void holdsWhereTheTestIsGreenOnTheBaseAndRedOnTheHeadNamingIt() {
    when(checkouts.run(
            eq(project), eq(BASE), eq(files), any(), any(), eq(List.of("run", "GuardTest"))))
        .thenReturn(new Result(0, "", ""));
    when(checkouts.run(
            eq(project), eq(REF), eq(files), any(), any(), eq(List.of("run", "GuardTest"))))
        .thenReturn(new Result(1, "FAILED GuardTest", ""));

    String unproven = proof.unproven(target, files, "GuardTest", replay);

    assertThat(unproven).isEmpty();
  }

  @Test
  @Tag("scenario:refine-change/a-change-is-red-on-the-base")
  void failsWhereTheTestIsRedOnTheBaseToo() {
    when(checkouts.run(eq(project), eq(BASE), any(), any(), any(), any()))
        .thenReturn(new Result(2, "FAILED GuardTest", ""));

    String unproven = proof.unproven(target, files, "GuardTest", replay);

    assertThat(unproven).isEqualTo("the change is red on the base too (exit 2)");
  }

  @Test
  @Tag("scenario:refine-change/a-change-is-green-on-the-head")
  void failsWhereTheTestIsGreenOnTheHead() {
    when(checkouts.run(any(), any(), any(), any(), any(), any())).thenReturn(new Result(0, "", ""));

    String unproven = proof.unproven(target, files, "GuardTest", replay);

    assertThat(unproven).isEqualTo("the change is green on the defect's head");
  }

  @Test
  @Tag("scenario:refine-change/the-red-run-does-not-name-the-test")
  void failsWhereTheRedRunDoesNotNameTheTest() {
    when(checkouts.run(eq(project), eq(BASE), any(), any(), any(), any()))
        .thenReturn(new Result(0, "", ""));
    when(checkouts.run(eq(project), eq(REF), any(), any(), any(), any()))
        .thenReturn(new Result(1, "cannot compile Other", "boom"));

    String unproven = proof.unproven(target, files, "GuardTest", replay);

    assertThat(unproven).isEqualTo("the red run does not name the test GuardTest");
  }

  @Test
  void saysWhichCommitsItWasGreenAndRedOn() {
    assertThat(ReplayProof.said(target)).isEqualTo("green on 11111111, red on aaaaaaaa");
  }
}
