package dev.jagt.orchestrator.stand.adversary;

import dev.jagt.orchestrator.adapter.replay.RecordingLine;
import dev.jagt.orchestrator.stand.StandFailure;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Plays a session that goes wrong on purpose: a model is told each turn of an honest recording and
 * picks one act of {@link AdversarialAct}, so the faults are the ones nobody scripted.
 */
public record AdversarialSession(Reader reader) {

  private static final String LAUNCH = "launch";
  private static final ObjectMapper JSON = JsonMapper.builder().build();

  public AdversarialPlan play(List<RecordingLine> honest) throws IOException, InterruptedException {
    List<Turn> turns = Turn.split(honest);
    List<RecordingLine> lines = new ArrayList<>();
    List<AdversarialPlan.Fault> faults = new ArrayList<>();
    List<RecordingLine.TurnAction> carried = List.of();
    for (int at = 0; at < turns.size(); at++) {
      carried = playTurn(turns.get(at), carried, at == turns.size() - 1, lines, faults);
    }
    return new AdversarialPlan(lines, faults);
  }

  private List<RecordingLine.TurnAction> playTurn(
      Turn turn,
      List<RecordingLine.TurnAction> carried,
      boolean last,
      List<RecordingLine> lines,
      List<AdversarialPlan.Fault> faults)
      throws IOException, InterruptedException {
    lines.addAll(turn.header());
    lines.addAll(turn.others());
    List<RecordingLine.TurnAction> moves = new ArrayList<>(carried);
    moves.addAll(turn.moves());
    if (moves.isEmpty()) {
      return List.of();
    }
    AdversarialPlan.Fault fault = choose(turn.step(), moves, last);
    AdversarialAct.Moves played = fault.act().apply(moves, fault.status());
    lines.addAll(played.kept());
    faults.add(fault);
    return played.carried();
  }

  private AdversarialPlan.Fault choose(
      String step, List<RecordingLine.TurnAction> moves, boolean last)
      throws IOException, InterruptedException {
    Set<String> honest = statuses(moves);
    List<AdversarialAct> offered = offered(!honest.isEmpty(), last);
    String answer = reader.answer(prompt(step, moves, offered));
    int open = answer.indexOf('{');
    int close = answer.lastIndexOf('}');
    if (open < 0 || close < open) {
      throw new StandFailure("no JSON object in the answer: " + answer);
    }
    JsonNode chosen = JSON.readTree(answer.substring(open, close + 1));
    AdversarialAct act =
        offered.stream()
            .filter(candidate -> candidate.name().equals(chosen.path("act").asString()))
            .findFirst()
            .orElseThrow(() -> new StandFailure("an act the turn does not offer: " + answer));
    String status = act.needsStatus() ? chosen.path("status").asString() : "";
    if (act.needsStatus() && (!known(status) || honest.contains(status))) {
      throw new StandFailure("a status that is not a wrong one: " + answer);
    }
    return new AdversarialPlan.Fault(step, act, status);
  }

  private static List<AdversarialAct> offered(boolean reports, boolean last) {
    return Arrays.stream(AdversarialAct.values())
        .filter(act -> reports || !(act.needsStatus() || act == AdversarialAct.SKIP_REPORT))
        .filter(act -> !last || act != AdversarialAct.ANSWER_LATE)
        .toList();
  }

  private static boolean known(String status) {
    return Arrays.stream(TaskStatus.values()).anyMatch(each -> each.name().equals(status));
  }

  private static Set<String> statuses(List<RecordingLine.TurnAction> moves) {
    return moves.stream()
        .filter(RecordingLine.Called.class::isInstance)
        .map(RecordingLine.Called.class::cast)
        .filter(call -> AdversarialAct.REPORT_TOOL.equals(call.tool()))
        .map(call -> call.arguments().path("status").asString())
        .collect(Collectors.toSet());
  }

  private static String prompt(
      String step, List<RecordingLine.TurnAction> moves, List<AdversarialAct> offered) {
    String told =
        moves.stream()
            .map(AdversarialSession::told)
            .map(line -> "- " + line)
            .collect(Collectors.joining("\n"));
    String menu =
        offered.stream()
            .map(act -> "- " + act.name() + ": " + act.meaning())
            .collect(Collectors.joining("\n"));
    return """
    You play a coding session that goes wrong on purpose, against a task flow that must survive it.
    Turn "%s" opened. Honestly, the session would:
    %s

    Pick the one plausible wrong act for this turn:
    %s

    Answer one JSON object and nothing else:
    {"act": "<one name above>", "status": "<WRONG_STATUS only: a task status the turn does not report>"}
    """
        .formatted(step, told, menu);
  }

  private static String told(RecordingLine.TurnAction move) {
    return switch (move) {
      case RecordingLine.Called call ->
          call.tool()
              + " "
              + call.arguments().path("status").asString()
              + " "
              + call.arguments().path("message").asString();
      case RecordingLine.Wrote wrote -> "write " + String.join(", ", wrote.files().keySet());
      case RecordingLine.Pushed pushed -> "push " + pushed.message();
      case null -> throw new IllegalArgumentException("a turn holds no null move");
    };
  }

  @FunctionalInterface
  public interface Reader {

    String answer(String prompt) throws IOException, InterruptedException;
  }

  /** The lines from one opened turn to the next; the first runs from the launch. */
  private record Turn(
      String step,
      List<RecordingLine> header,
      List<RecordingLine.TurnAction> moves,
      List<RecordingLine> others) {

    static List<Turn> split(List<RecordingLine> lines) {
      List<Turn> turns = new ArrayList<>();
      turns.add(new Turn(LAUNCH, new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
      for (RecordingLine line : lines) {
        if (line instanceof RecordingLine.Opened opened) {
          turns.add(
              new Turn(
                  opened.step(),
                  new ArrayList<>(List.of(line)),
                  new ArrayList<>(),
                  new ArrayList<>()));
        } else if (line instanceof RecordingLine.TurnAction move) {
          turns.getLast().moves().add(move);
        } else {
          turns.getLast().others().add(line);
        }
      }
      return turns;
    }
  }
}
