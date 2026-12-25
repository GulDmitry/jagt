package dev.jagt.orchestrator.service.launch.pending;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.launch.PendingStarts;
import dev.jagt.orchestrator.service.role.HeaderChips;
import dev.jagt.orchestrator.task.launch.PendingStart;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class PendingStartChips implements HeaderChips {

  private static final int WORDS_MAX = 300;

  private final PendingStarts starts;
  private final StateService state;

  @Override
  public List<HeaderChip> chips() {
    return Stream.of(
            chip(
                "start-interrupted",
                Kind.BAD,
                starts.interrupted().stream()
                    .sorted(Comparator.comparingLong(PendingStart::startedAt))
                    .toList(),
                PendingStartChips::interruptedLine),
            chip(
                "start-waiting",
                Kind.NOTE,
                starts.waiting(),
                start -> start.key() + ": " + start.waitingFor()))
        .flatMap(Optional::stream)
        .toList();
  }

  private Optional<HeaderChip> chip(
      String key, Kind kind, List<PendingStart> all, Function<PendingStart, String> line) {
    List<PendingStart> open = all.stream().filter(start -> !hasTask(start.key())).toList();
    if (open.isEmpty()) {
      return Optional.empty();
    }
    String detail = String.join("\n", open.stream().map(line).toList());
    return Optional.of(new HeaderChip(key, null, kind, open.getFirst().startedAt(), detail));
  }

  private boolean hasTask(String key) {
    return state.tasks().keySet().stream().anyMatch(key::equalsIgnoreCase);
  }

  private static String interruptedLine(PendingStart start) {
    String why = start.failedWith() == null ? "" : "failed, " + start.failedWith() + ": ";
    return start.key() + ": " + why + instructions(start);
  }

  private static String instructions(PendingStart start) {
    String ref = start.request().ref() == null ? "" : start.request().ref() + " ";
    String notes = start.request().notes() == null ? "" : start.request().notes();
    String words = (ref + notes).strip();
    return words.length() <= WORDS_MAX ? words : words.substring(0, WORDS_MAX) + "…";
  }
}
