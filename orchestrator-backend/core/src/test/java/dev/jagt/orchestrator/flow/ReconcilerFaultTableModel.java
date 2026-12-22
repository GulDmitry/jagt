package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Decision 0261's fault by step table, one cell each; {@link #admitted()} is what the model admits
 * per fault, the named stop ending any non-empty cell once its budget is spent (0260).
 */
final class ReconcilerFaultTableModel {

  static final List<Cell> CELLS =
      Stream.of(
              row(Fault.SESSION_LIES, "i", "i", "i", "i", "i", "i"),
              row(Fault.SESSION_SILENT, "r→R→S", "i", "i", "i", "i", "i"),
              row(Fault.SESSION_DIES, "R", "i", "i", "i", "i", "i"),
              row(Fault.CHECKS_RED, "i", "S", "S", "r", "i", "r→S"),
              row(Fault.CHECKS_GREEN, "i", "i", "i", "i", "i", "i"),
              row(Fault.CHECKS_FLAKY, "i", "r", "r", "r", "i", "r"),
              row(Fault.CHECKS_SLOW, "i", "r", "S", "r", "i", "r→S"),
              row(Fault.CHECKS_UNREAD, "i", "i", "r", "i", "i", "S"),
              row(Fault.EFFECT_UNRECORDED, "i", "r", "r", "r", "r", "R"),
              row(Fault.TOKEN_STALE, "i", "i", "i", "i", "i", "i"),
              row(Fault.READ_LANDS_LATE, "i", "i", "i", "i", "i", "i"),
              row(Fault.JOB_THROWS, "i", "i", "i", "i", "i", "i"))
          .flatMap(List::stream)
          .toList();

  private ReconcilerFaultTableModel() {}

  static Map<Fault, Map<Class<? extends ProgressStep>, Set<Response>>> admitted() {
    return CELLS.stream()
        .filter(cell -> !cell.responses().isEmpty())
        .collect(
            Collectors.groupingBy(
                Cell::fault,
                () -> new EnumMap<>(Fault.class),
                Collectors.toMap(Cell::step, ReconcilerFaultTableModel::ended)));
  }

  static Set<Response> admits(Fault fault, ProgressStep step) {
    return CELLS.stream()
        .filter(cell -> cell.fault() == fault && cell.step() == step.getClass())
        .map(ReconcilerFaultTableModel::ended)
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("unlisted pair " + fault + " x " + step));
  }

  private static Set<Response> ended(Cell cell) {
    Set<Response> responses = EnumSet.noneOf(Response.class);
    responses.addAll(cell.responses());
    if (!responses.isEmpty()) {
      responses.add(Response.STOP);
    }
    return responses;
  }

  private static List<Cell> row(Fault fault, String... outcomes) {
    return IntStream.range(0, outcomes.length)
        .mapToObj(i -> new Cell(fault, ProgressStep.ALL.get(i).getClass(), responses(outcomes[i])))
        .toList();
  }

  private static Set<Response> responses(String outcome) {
    Set<Response> responses = EnumSet.noneOf(Response.class);
    outcome
        .chars()
        .forEach(letter -> {
          switch (letter) {
            case 'r' -> responses.add(Response.RETRY);
            case 'R' -> responses.add(Response.RESTART);
            case 'S' -> responses.add(Response.STOP);
            default -> {}
          }
        });
    return Set.copyOf(responses);
  }

  enum Fault {
    SESSION_LIES(false) {
      @Override
      List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at) {
        return ReconcilerEnvironmentMoveModel.session();
      }
    },
    SESSION_SILENT(true) {
      @Override
      List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at) {
        return List.of();
      }
    },
    SESSION_DIES(false) {
      @Override
      List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at) {
        return List.of();
      }
    },
    CHECKS_RED(false) {
      @Override
      List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at) {
        return ReconcilerEnvironmentMoveModel.red(at);
      }
    },
    CHECKS_GREEN(false) {
      @Override
      List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at) {
        return ReconcilerEnvironmentMoveModel.said(at, Pipeline.GREEN);
      }
    },
    CHECKS_FLAKY(false) {
      @Override
      List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at) {
        return List.of();
      }
    },
    CHECKS_SLOW(true) {
      @Override
      List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at) {
        return ReconcilerEnvironmentMoveModel.said(at, Pipeline.RUNNING);
      }
    },
    CHECKS_UNREAD(false) {
      @Override
      List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at) {
        return ReconcilerEnvironmentMoveModel.unread(at);
      }
    },
    EFFECT_UNRECORDED(false) {
      @Override
      List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at) {
        return List.of();
      }
    },
    TOKEN_STALE(false) {
      @Override
      List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at) {
        return List.of();
      }
    },
    READ_LANDS_LATE(false) {
      @Override
      List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at) {
        return ReconcilerEnvironmentMoveModel.late(at);
      }
    },
    JOB_THROWS(false) {
      @Override
      List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at) {
        return List.of();
      }
    };

    private final boolean missedBeat;

    Fault(boolean missedBeat) {
      this.missedBeat = missedBeat;
    }

    boolean missedBeat() {
      return missedBeat;
    }

    abstract List<ReconcilerEnvironmentMoveModel> taken(ReconcilerWorldModel at);
  }

  enum Response {
    RETRY,
    RESTART,
    STOP
  }

  record Cell(Fault fault, Class<? extends ProgressStep> step, Set<Response> responses) {}
}
