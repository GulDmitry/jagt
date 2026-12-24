package dev.jagt.orchestrator.job.refine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.refine.RefineCursors.Cursors;
import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.source.RefineItem;
import dev.jagt.orchestrator.job.refine.source.RefineSource;
import dev.jagt.orchestrator.job.refine.source.RefineSources;
import dev.jagt.orchestrator.job.refine.source.SourceUnreadable;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RefineRunTest {

  private final FakeClock clock = new FakeClock();
  private final RefineCursors cursors = mock(RefineCursors.class);
  private final RefineSource stops = mock(RefineSource.class);
  private final RefineSource checks = mock(RefineSource.class);
  private final List<RefineItem> kept = new ArrayList<>();
  private final RefineRun run =
      new RefineRun(new RefineSources(List.of(stops, checks)), cursors, clock);

  @Test
  @Tag("scenario:refine/the-interval-has-not-passed")
  void readsNothingBeforeTheIntervalHasPassed() {
    when(cursors.load())
        .thenReturn(new Cursors(clock.millis() - Duration.ofHours(23).toMillis(), Map.of()));

    List<RefineItem> items = run.collect(Settings.defaults(true), kept::addAll);

    assertThat(items).isEmpty();
    verify(stops, never()).since(0);
    verify(cursors, never()).save(any());
  }

  @Test
  @Tag("scenario:refine/new-stops-are-recorded")
  void movesEachSourcesCursorToItsOwnNewestItem() {
    when(stops.id()).thenReturn("stops");
    when(checks.id()).thenReturn("red-checks");
    when(cursors.load()).thenReturn(new Cursors(0, Map.of("stops", 5L, "red-checks", 7L)));
    RefineItem older = new RefineItem("stops", 40, "ABC-42", "a", "");
    RefineItem newer = new RefineItem("stops", 50, "ABC-43", "b", "");
    RefineItem red = new RefineItem("red-checks", 30, "ABC-44", "t", "");
    when(stops.since(5)).thenReturn(List.of(older, newer));
    when(checks.since(7)).thenReturn(List.of(red));

    List<RefineItem> items = run.collect(Settings.defaults(true), kept::addAll);

    assertThat(items).containsExactly(older, newer, red);
    assertThat(kept).containsExactly(older, newer, red);
    verify(cursors).save(new Cursors(clock.millis(), Map.of("stops", 50L, "red-checks", 30L)));
  }

  @Test
  @Tag("scenario:refine/a-source-cannot-be-read")
  void keepsCursorOfSourceThatCouldNotBeReadAndReadsTheOthers() {
    when(stops.id()).thenReturn("stops");
    when(checks.id()).thenReturn("red-checks");
    when(cursors.load()).thenReturn(new Cursors(0, Map.of("stops", 5L)));
    when(stops.since(5))
        .thenThrow(new SourceUnreadable(Path.of("stops.jsonl"), new RuntimeException("x")));
    RefineItem red = new RefineItem("red-checks", 30, "ABC-44", "t", "");
    when(checks.since(0)).thenReturn(List.of(red));

    List<RefineItem> items = run.collect(Settings.defaults(true), kept::addAll);

    assertThat(items).containsExactly(red);
    verify(cursors).save(new Cursors(clock.millis(), Map.of("stops", 5L, "red-checks", 30L)));
  }
}
