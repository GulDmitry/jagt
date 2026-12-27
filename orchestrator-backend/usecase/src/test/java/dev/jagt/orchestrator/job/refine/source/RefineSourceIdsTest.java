package dev.jagt.orchestrator.job.refine.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.job.checker.wiring.CheckerLedgers;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.service.role.RoleKits;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import org.junit.jupiter.api.Test;

class RefineSourceIdsTest {

  @Test
  void theStopsSourceIsKnownByItsKey() {
    StopsSource source = new StopsSource(mock(RecordLines.class), mock(RecordPaths.class));

    assertThat(source.id()).isEqualTo("stops");
  }

  @Test
  void theUndoneVerdictsSourceIsKnownByItsKey() {
    UndoneVerdictsSource source = new UndoneVerdictsSource(mock(FinishedTasks.class));

    assertThat(source.id()).isEqualTo("master-disagreements");
  }

  @Test
  void theCheckerFailuresSourceIsKnownByItsKey() {
    CheckerFailuresSource source =
        new CheckerFailuresSource(mock(RoleKits.class), mock(CheckerLedgers.class));

    assertThat(source.id()).isEqualTo("checker-failures");
  }
}
