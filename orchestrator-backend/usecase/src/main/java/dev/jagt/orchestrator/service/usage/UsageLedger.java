package dev.jagt.orchestrator.service.usage;

import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.task.text.FileSnapshot;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Spend summed per period and kind beside `state.json`, so it outlives a restart: a day for {@link
 * #DAYS}, then its month for {@link #MONTHS}, then its year, folded on every write so the file
 * stays bounded.
 */
@Component
@Slf4j
public class UsageLedger {

  static final int DAYS = 90;
  static final int MONTHS = 24;

  private final ObjectMapper mapper;
  private final Path file;
  private final Clock clock;
  private final FileSnapshot<Rows> held = new FileSnapshot<>();

  public UsageLedger(ObjectMapper mapper, RecordPaths records, Clock clock) {
    this.mapper = mapper;
    this.file = records.usageByDay();
    this.clock = clock;
  }

  /**
   * A line it cannot parse is written back as it was, and an unreadable file is left untouched. The
   * file is parsed once and again only after something else changed it.
   */
  public synchronized void add(AssistantCallKind kind, TokenUsage usage) {
    try {
      Rows rows = Files.isRegularFile(file) ? held.read(file, this::load) : Rows.NONE;
      Map<String, Spend> periods = new LinkedHashMap<>();
      LocalDate today = LocalDate.now(clock);
      rows.spends()
          .forEach(spend ->
              fold(
                  periods,
                  period(start(spend.period()), today),
                  spend.kind(),
                  spend.usage(),
                  spend.maxCallCostUsd()));
      fold(periods, today.toString(), kind, usage, usage.costUsd());
      List<String> lines = new ArrayList<>(rows.unreadable());
      for (Spend spend : periods.values()) {
        lines.add(mapper.writeValueAsString(written(spend)));
      }
      KeptRecords.write(
              file,
              lines.stream()
                  .map(line -> line + "\n")
                  .collect(Collectors.joining())
                  .getBytes(StandardCharsets.UTF_8))
          .orThrow("cannot write " + file);
      held.remember(file, new Rows(rows.unreadable(), List.copyOf(periods.values())));
    } catch (IOException | UncheckedIOException | JacksonException | DateTimeException e) {
      log.atWarn()
          .setMessage("usage not recorded")
          .addKeyValue("kind", kind)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "day total short")
          .log();
    }
  }

  private Rows load(Path path) throws IOException {
    List<String> unreadable = new ArrayList<>();
    List<Spend> spends = new ArrayList<>();
    for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
      if (!line.isBlank()) {
        parsed(line).ifPresentOrElse(spends::add, () -> unreadable.add(line));
      }
    }
    return new Rows(List.copyOf(unreadable), List.copyOf(spends));
  }

  private static void fold(
      Map<String, Spend> periods,
      String period,
      AssistantCallKind kind,
      TokenUsage usage,
      double maxCallCostUsd) {
    periods.merge(
        period + kind.name(),
        new Spend(period, kind, usage, maxCallCostUsd),
        (was, added) ->
            new Spend(
                period,
                kind,
                was.usage().plus(added.usage()),
                Math.max(was.maxCallCostUsd(), added.maxCallCostUsd())));
  }

  private ObjectNode written(Spend spend) {
    ObjectNode usage = mapper.valueToTree(spend.usage());
    usage.put("maxCallCostUsd", spend.maxCallCostUsd());
    ObjectNode row = mapper.createObjectNode();
    row.put("period", spend.period());
    row.put("kind", spend.kind().name());
    row.set("usage", usage);
    return row;
  }

  static String period(LocalDate day, LocalDate today) {
    if (day.isAfter(today.minusDays(DAYS))) {
      return day.toString();
    }
    return day.isAfter(today.minusMonths(MONTHS))
        ? YearMonth.from(day).toString()
        : Year.from(day).toString();
  }

  private static LocalDate start(String period) {
    return switch (period.length()) {
      case 4 -> Year.parse(period).atDay(1);
      case 7 -> YearMonth.parse(period).atDay(1);
      default -> LocalDate.parse(period);
    };
  }

  private Optional<Spend> parsed(String line) {
    try {
      JsonNode row = mapper.readTree(line);
      JsonNode usage = row.required("usage");
      return Optional.of(
          new Spend(
              row.required("period").asString(),
              AssistantCallKind.valueOf(row.required("kind").asString()),
              mapper.treeToValue(usage, TokenUsage.class),
              usage.path("maxCallCostUsd").asDouble(0)));
    } catch (JacksonException | IllegalArgumentException e) {
      log.atWarn()
          .setMessage("usage line unreadable")
          .addKeyValue("file", file)
          .addKeyValue("cause", e.toString())
          .log();
      return Optional.empty();
    }
  }

  /**
   * {@code period} is a day, a month or a year: 2026-10-13, 2026-10 or 2026. {@code maxCallCostUsd}
   * is the dearest single call, 0 on a row written before it was kept.
   */
  public record Spend(
      String period, AssistantCallKind kind, TokenUsage usage, double maxCallCostUsd) {}

  private record Rows(List<String> unreadable, List<Spend> spends) {

    static final Rows NONE = new Rows(List.of(), List.of());
  }
}
