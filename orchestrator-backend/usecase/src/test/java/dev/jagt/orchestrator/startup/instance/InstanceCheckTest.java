package dev.jagt.orchestrator.startup.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Problem;
import java.util.List;
import org.junit.jupiter.api.Test;

class InstanceCheckTest {

  private final FilesRefusals files = mock(FilesRefusals.class);
  private final HostRefusals host = mock(HostRefusals.class);
  private final RepositoryLocks locks = mock(RepositoryLocks.class);

  @Test
  void reportsEveryPartsProblemsInOneList() {
    when(files.problems()).thenReturn(List.of(new Problem("a", "files")));
    when(host.problems()).thenReturn(List.of(new Problem("b", "host")));
    when(locks.problems()).thenReturn(List.of(new Problem("c", "locks")));

    assertThat(new InstanceCheck(files, host, locks).problems())
        .extracting(Problem::key)
        .containsExactly("a", "b", "c");
  }

  @Test
  void runsWhateverTheMachineIsBecauseItReadsJagtsOwnConfiguration() {
    assertThat(new InstanceCheck(files, host, locks).machine()).isFalse();
  }
}
