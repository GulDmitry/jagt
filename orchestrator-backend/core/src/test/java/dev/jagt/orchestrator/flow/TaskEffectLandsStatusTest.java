package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.jagt.orchestrator.port.codehost.PushedTips;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TaskEffectLandsStatusTest {

  static Stream<Arguments> effects() {
    return Stream.of(
        arguments(new TaskEffect.Lands(TaskStatus.REVIEWED), true),
        arguments(new TaskEffect.DeclinesRound("checker"), true),
        arguments(new TaskEffect.SeesHead(new PushedTips("abc123")), false));
  }

  @ParameterizedTest
  @MethodSource("effects")
  void anEffectLandsStatusOnlyWhereItWritesOne(TaskEffect effect, boolean lands) {
    assertThat(effect.landsStatus()).isEqualTo(lands);
  }
}
