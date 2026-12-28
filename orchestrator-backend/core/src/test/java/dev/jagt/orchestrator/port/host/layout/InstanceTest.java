package dev.jagt.orchestrator.port.host.layout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class InstanceTest {

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"  ", "live"})
  void isTheLiveInstanceWhenUnsetBlankOrNamedLive(String named) {
    Instance instance = Instance.of(named);

    assertThat(instance.isLive()).isTrue();
    assertThat(instance.name()).isEqualTo("live");
  }

  @Test
  void isCopyWhenNamedAnythingElse() {
    assertThat(Instance.of(" t1 ").isLive()).isFalse();
    assertThat(Instance.of(" t1 ").name()).isEqualTo("t1");
  }

  @ParameterizedTest
  @ValueSource(strings = {"Live", "a b", "../x", "-a", "a_b", "a123456789012345678901234567890b"})
  void refusesNameThatCouldLeaveItsFolderOrIsNotLowerCase(String named) {
    assertThatThrownBy(() -> Instance.of(named)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void acceptsNameOfThirtyOneCharacters() {
    assertThat(Instance.of("a1234567890123456789012345678-9").name()).hasSize(31);
  }

  @Test
  void keepsCopyOffTheDefaultServer() {
    assertThat(Instance.of("t1").socket()).isEqualTo("jagt-t1");
  }
}
