package dev.jagt.orchestrator.job.refine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.refine.RefineCursors.Cursors;
import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.source.RefineItem;
import dev.jagt.orchestrator.job.refine.source.RefineSource;
import dev.jagt.orchestrator.job.refine.source.RefineSources;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RefineRunIntervalTest {

  private final FakeClock clock = new FakeClock();
  private final RefineCursors cursors = mock(RefineCursors.class);
  private final RefineSource stops = mock(RefineSource.class);
  private final RefineRun run = new RefineRun(new RefineSources(List.of(stops)), cursors, clock);

  @Test
  @Tag("scenario:refine/the-interval-has-not-passed")
  void readsTheSourcesWhenTheIntervalHasPassedExactly() {
    when(stops.id()).thenReturn("stops");
    when(cursors.load())
        .thenReturn(new Cursors(clock.millis() - Duration.ofHours(24).toMillis(), Map.of()));
    RefineItem item = new RefineItem("stops", 50, "ABC-42", "a", "");
    when(stops.since(0)).thenReturn(List.of(item));

    List<RefineItem> items = run.collect(Settings.defaults(true), _ -> {});

    assertThat(items).containsExactly(item);
  }
}
