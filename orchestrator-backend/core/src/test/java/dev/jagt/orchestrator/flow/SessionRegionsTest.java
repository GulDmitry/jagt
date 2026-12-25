package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.statechart.Macrostep;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class SessionRegionsTest {

  private final TaskChart taskChart = new TaskChart(Composition.builtIn());

  static Stream<Arguments> edgesTaken() {
    Generation start = new Generation(Generation.Kind.SESSION_START, "0");
    SessionSign work = new SessionSign.WorkStarted();
    SessionSign called = new SessionSign.Called();
    SessionSign tool = new SessionSign.ToolUsed();
    SessionSign reported = new SessionSign.Reported();
    SessionSign logged = new SessionSign.LogNamed("l");
    SessionSign running =
        new SessionSign.Read(Session.Window.State.RUNNING, 0, 0, 0, 0, null, null);
    SessionSign dead =
        new SessionSign.Read(Session.Window.State.DEAD_SHELL, 0, 0, 0, 0, null, null);
    SessionSign missing =
        new SessionSign.Read(Session.Window.State.MISSING, 0, 0, 0, 0, null, null);
    SessionSign ended = new SessionSign.Ended("e");
    SessionSign restarted = new SessionSign.Restarted("r");
    SessionSign turnEnded = new SessionSign.TurnEnded("l");
    SessionSign turnFailed = new SessionSign.TurnFailed("c");
    return Stream.of(
        arguments(
            Map.of("session", "NONE"),
            false,
            new TaskMove.Signed(start, work),
            Map.of("session", "WORKING"),
            new TaskEffect.Signs(work),
            true),
        arguments(
            Map.of("session", "GONE"),
            false,
            new TaskMove.Signed(start, work),
            Map.of("session", "WORKING"),
            new TaskEffect.Signs(work),
            true),
        arguments(
            Map.of("session", "QUIET"),
            false,
            new TaskMove.Signed(start, called),
            Map.of("session", "WORKING"),
            new TaskEffect.Signs(called),
            true),
        arguments(
            Map.of("session", "FAILED"),
            false,
            new TaskMove.Signed(start, tool),
            Map.of("session", "WORKING"),
            new TaskEffect.Signs(tool),
            true),
        arguments(
            Map.of("session", "IDLE"),
            false,
            new TaskMove.Signed(start, reported),
            Map.of("session", "IDLE"),
            new TaskEffect.Signs(reported),
            true),
        arguments(
            Map.of("session", "QUIET"),
            false,
            new TaskMove.Signed(start, logged),
            Map.of("session", "QUIET"),
            new TaskEffect.Signs(logged),
            true),
        arguments(
            Map.of("session", "WORKING"),
            false,
            new TaskMove.Signed(start, running),
            Map.of("session", "QUIET"),
            new TaskEffect.Signs(running),
            true),
        arguments(
            Map.of("session", "NONE"),
            false,
            new TaskMove.Signed(start, running),
            Map.of("session", "QUIET"),
            new TaskEffect.Signs(running),
            true),
        arguments(
            Map.of("session", "FAILED"),
            false,
            new TaskMove.Signed(start, running),
            Map.of("session", "FAILED"),
            new TaskEffect.Signs(running),
            true),
        arguments(
            Map.of("session", "GONE"),
            false,
            new TaskMove.Signed(start, running),
            Map.of("session", "GONE"),
            new TaskEffect.Signs(running),
            true),
        arguments(
            Map.of("session", "WORKING"),
            false,
            new TaskMove.Signed(start, dead),
            Map.of("session", "GONE"),
            new TaskEffect.Signs(dead),
            true),
        arguments(
            Map.of("session", "FAILED"),
            false,
            new TaskMove.Signed(start, missing),
            Map.of("session", "GONE"),
            new TaskEffect.Signs(missing),
            true),
        arguments(
            Map.of("session", "FAILED"),
            false,
            new TaskMove.Signed(start, ended),
            Map.of("session", "GONE"),
            new TaskEffect.Signs(ended),
            true),
        arguments(
            Map.of("session", "GONE"),
            false,
            new TaskMove.Signed(start, restarted),
            Map.of("session", "IDLE"),
            new TaskEffect.Signs(restarted),
            true),
        arguments(
            Map.of("session", "NONE"),
            false,
            new TaskMove.Signed(start, turnEnded),
            Map.of("session", "IDLE"),
            new TaskEffect.Signs(turnEnded),
            true),
        arguments(
            Map.of("session", "QUIET"),
            false,
            new TaskMove.Signed(start, turnFailed),
            Map.of("session", "FAILED"),
            new TaskEffect.Signs(turnFailed),
            true),
        arguments(
            Map.of("session", "FAILED"),
            false,
            new TaskMove.Signed(start, turnFailed),
            Map.of("session", "FAILED"),
            new TaskEffect.Signs(turnFailed),
            true));
  }

  static Stream<Arguments> edgesNotTaken() {
    Generation start = new Generation(Generation.Kind.SESSION_START, "0");
    SessionSign turnEnded = new SessionSign.TurnEnded("l");
    SessionSign turnFailed = new SessionSign.TurnFailed("c");
    return Stream.of(
        arguments(
            Map.of("session", "FAILED"),
            false,
            new TaskMove.Signed(start, turnEnded),
            Map.of("session", "FAILED"),
            new TaskEffect.Signs(turnEnded),
            false),
        arguments(
            Map.of("session", "GONE"),
            false,
            new TaskMove.Signed(start, turnEnded),
            Map.of("session", "GONE"),
            new TaskEffect.Signs(turnEnded),
            false),
        arguments(
            Map.of("session", "GONE"),
            false,
            new TaskMove.Signed(start, turnFailed),
            Map.of("session", "GONE"),
            new TaskEffect.Signs(turnFailed),
            false));
  }

  static Stream<Arguments> startsOver() {
    return Stream.of(
        arguments(
            Map.of("session", "WORKING"),
            false,
            new TaskMove.SessionStartedOver(),
            Map.of("session", "NONE"),
            new TaskEffect.RestartsSession(),
            true),
        arguments(
            Map.of("session", "NONE"),
            false,
            new TaskMove.SessionStartedOver(),
            Map.of("session", "NONE"),
            new TaskEffect.RestartsSession(),
            true));
  }

  static Stream<Arguments> asks() {
    Generation start = new Generation(Generation.Kind.SESSION_START, "0");
    SessionSign asked = new SessionSign.Asked(null, SessionSign.Asked.Channel.HOOK);
    return Stream.of(
        arguments(
            Map.of("report", "PLAIN"),
            false,
            new TaskMove.Signed(start, asked),
            Map.of("report", "PERMISSION"),
            new TaskEffect.Signs(asked),
            true),
        arguments(
            Map.of("report", "QUESTION"),
            false,
            new TaskMove.Signed(start, asked),
            Map.of("report", "QUESTION"),
            new TaskEffect.Signs(asked),
            false),
        arguments(
            Map.of("report", "PERMISSION"),
            false,
            new TaskMove.Signed(start, asked),
            Map.of("report", "PERMISSION"),
            new TaskEffect.Signs(asked),
            false));
  }

  static Stream<Arguments> workStarts() {
    Generation start = new Generation(Generation.Kind.SESSION_START, "0");
    SessionSign work = new SessionSign.WorkStarted();
    return Stream.of(
        arguments(
            Map.of("report", "PERMISSION", "session", "IDLE"),
            true,
            new TaskMove.Signed(start, work),
            Map.of("report", "PLAIN", "session", "WORKING"),
            new TaskEffect.Signs(work),
            true),
        arguments(
            Map.of("report", "PERMISSION", "session", "IDLE"),
            false,
            new TaskMove.Signed(start, work),
            Map.of("report", "PERMISSION", "session", "WORKING"),
            new TaskEffect.Signs(work),
            true),
        arguments(
            Map.of("report", "QUESTION", "session", "IDLE"),
            true,
            new TaskMove.Signed(start, work),
            Map.of("report", "QUESTION", "session", "WORKING"),
            new TaskEffect.Signs(work),
            true));
  }

  @ParameterizedTest
  @MethodSource({"edgesTaken", "edgesNotTaken", "startsOver", "asks", "workStarts"})
  void movesTheSessionRegionAndReportOnlyAlongTheEdgesThePhaseHas(
      Map<String, String> before,
      boolean stampedAsk,
      TaskMove move,
      Map<String, String> after,
      TaskEffect effect,
      boolean emitted) {
    Map<String, String> plain = new HashMap<>(taskChart.chart().initial().toPlain());
    plain.putAll(before);

    Macrostep<TaskEffect> stepped =
        taskChart
            .chart()
            .step(
                taskChart.chart().configuration(plain),
                new ChartFacts(stampedAsk, Map.of(), Facts.defaults(), ChartFacts.PROJECTED),
                move);

    assertThat(stepped.configuration().toPlain()).containsAllEntriesOf(after);
    assertThat(stepped.effects().contains(effect)).isEqualTo(emitted);
  }
}
