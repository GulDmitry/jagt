package dev.jagt.orchestrator.job.refine;

import dev.jagt.orchestrator.job.refine.RefineCursors.Cursors;
import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.source.RefineItem;
import dev.jagt.orchestrator.job.refine.source.RefineSource;
import dev.jagt.orchestrator.job.refine.source.RefineSources;
import dev.jagt.orchestrator.job.refine.source.SourceUnreadable;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** One tick: when the interval has passed, the items the sources recorded since their cursors. */
@Component
@RequiredArgsConstructor
@Slf4j
public class RefineRun {

  private final RefineSources sources;
  private final RefineCursors cursors;
  private final Clock clock;

  /** Whether {@code schedule.intervalHours} has passed since the last run. */
  boolean due(Settings settings) {
    return clock.millis() - cursors.load().lastRun()
        >= Duration.ofHours(settings.intervalHours()).toMillis();
  }

  List<RefineItem> collect(Settings settings, Consumer<List<RefineItem>> keep) {
    if (!due(settings)) {
      return List.of();
    }
    Cursors standing = cursors.load();
    long now = clock.millis();
    Cursors next = standing.ran(now);
    List<RefineItem> collected = new ArrayList<>();
    for (RefineSource source : sources.all()) {
      List<RefineItem> items = read(source, standing.of(source.id()));
      if (!items.isEmpty()) {
        next = next.moved(source.id(), items.getLast().at());
      }
      collected.addAll(items);
    }
    if (!collected.isEmpty()) {
      keep.accept(collected);
    }
    cursors.save(next);
    return collected;
  }

  private static List<RefineItem> read(RefineSource source, long cursor) {
    try {
      return source.since(cursor);
    } catch (SourceUnreadable unreadable) {
      log.atWarn()
          .setMessage("refine source unreadable")
          .addKeyValue("key", source.id())
          .addKeyValue("cause", unreadable.toString())
          .addKeyValue("effect", "its cursor stays and it is read again next run")
          .log();
      return List.of();
    }
  }
}
