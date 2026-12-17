package dev.jagt.orchestrator.port.host.layout;

import dev.jagt.orchestrator.port.host.Layout;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** Where what an older version kept flat beside its state belongs now. */
@RequiredArgsConstructor
public class OlderPlacements {

  private static final String MD = ".md";

  private final Layout layout;
  private final MarkerPaths markers;
  private final RecordPaths records;
  private final TaskPaths tasks;

  /**
   * What an older version kept flat beside its state, by that name, with where it belongs now.
   * {@code master-token} is absent: it is drawn anew at each start.
   */
  public Map<String, Path> placed() {
    Map<String, Path> placed = new LinkedHashMap<>();
    String state = layout.stateFile().getFileName().toString();
    placed.put("state.json", layout.stateFile());
    placed.put("state.json.bak", markers.beside(state + ".bak"));
    placed.put("state.json.corrupt", markers.beside(state + ".corrupt"));
    placed.put("act-stopped", markers.actStopped());
    placed.put("board-stopped", markers.boardStopped());
    placed.put("act-strikes", markers.actStrikes());
    placed.put("alive", markers.alive());
    placed.put("intake-turned-away", markers.intakeTurnedAway());
    placed.put("usage-alerts.properties", markers.usageAlerts());
    for (Path record :
        List.of(
            records.usageByDay(),
            records.finished(),
            records.misses(),
            records.interactions(),
            records.stops(),
            records.stopsReviewed())) {
      placed.put(record.getFileName().toString(), record);
      placed.put(record.getFileName() + ".1", records.record(record.getFileName() + ".1"));
    }
    return placed;
  }

  /** Each older folder, with where an entry of it named so belongs now. */
  public Map<String, Function<String, Path>> placedEntries() {
    Map<String, Function<String, Path>> entries = new LinkedHashMap<>();
    entries.put("plan-baselines", name -> tasks.planBaseline(stem(name)));
    entries.put("ticket-texts", name -> tasks.ticketText(stem(name)));
    entries.put("archive", layout.archive()::resolve);
    entries.put("repos", layout::clone);
    entries.put("logs", layout.logs()::resolve);
    entries.put("memory", layout.memory()::resolve);
    return entries;
  }

  /** The file a checker's verdicts were kept in beside the old state, else nothing. */
  public @Nullable Path placedVerdicts(String name) {
    return name.endsWith("-verdicts") ? markers.beside(name) : null;
  }

  /**
   * Where the verdicts were kept while the role was called qa; read while the new file is absent.
   */
  public Path legacyQaVerdicts() {
    return markers.beside("qa-verdicts");
  }

  private static String stem(String fileName) {
    return fileName.endsWith(MD)
        ? fileName.substring(0, fileName.length() - MD.length())
        : fileName;
  }

  /**
   * An entry an older version kept flat beside its state, by {@code name}, and where it belongs
   * now.
   */
  public record OlderPlacement(String name, Path to) {}
}
