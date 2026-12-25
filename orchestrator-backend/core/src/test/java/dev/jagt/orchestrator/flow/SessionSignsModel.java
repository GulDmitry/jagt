package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

final class SessionSignsModel {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  private static final Generation REPLACED = new Generation(Generation.Kind.SESSION_START, "99");

  private static final long TICK_MILLIS = 1_000L;

  private SessionSignsModel() {}

  static Session landed(List<Moment> moments) {
    return landedAmid(moments, List.of());
  }

  static Session landedAmid(List<Moment> moments, List<SessionSign> replacedSigns) {
    TaskState held = start();
    for (int at = 0; at < moments.size(); at++) {
      Moment moment = moments.get(at);
      if (!replacedSigns.isEmpty()) {
        held =
            REDUCER
                .turns()
                .signed(held, REPLACED, replacedSigns.get(at % replacedSigns.size()), moment.at());
      }
      held = REDUCER.turns().signed(held, moment.sign(), moment.at());
    }
    return held.work().session();
  }

  static List<Moment> spaced(List<SessionSign> signs) {
    return IntStream.range(0, signs.size())
        .mapToObj(at -> new Moment(TICK_MILLIS * (at + 1), signs.get(at)))
        .toList();
  }

  static List<Moment> ties(List<List<SessionSign>> groups) {
    return IntStream.range(0, groups.size())
        .boxed()
        .flatMap(group ->
            groups.get(group).stream().map(sign -> new Moment(TICK_MILLIS * (group + 1), sign)))
        .toList();
  }

  static List<Moment> tiesReordered(List<List<SessionSign>> groups, long seed) {
    Random random = new Random(seed);
    return ties(groups.stream().map(group -> shuffled(group, random)).toList());
  }

  private static List<SessionSign> shuffled(List<SessionSign> group, Random random) {
    List<SessionSign> copy = new ArrayList<>(group);
    Collections.shuffle(copy, random);
    return copy;
  }

  private static TaskState start() {
    return TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
        .ticket(tb -> tb.alias("ABC-42"))
        .build();
  }

  record Moment(long at, SessionSign sign) {}
}
