package dev.jagt.orchestrator.adapter.host;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.HostMachine;
import org.junit.jupiter.api.Test;

abstract class SystemHostContractTest {

  abstract HostMachine host();

  @Test
  void variableNobodySetIsEmpty() {
    assertThat(host().env("JAGT_NO_SUCH_VARIABLE")).isEmpty();
  }

  @Test
  void binaryNothingHasIsNotOnPath() {
    assertThat(host().onPath("jagt-no-such-binary")).isFalse();
  }

  @Test
  void binaryNothingHasResolvesToItsBareName() {
    assertThat(host().resolve("jagt-no-such-binary")).isEqualTo("jagt-no-such-binary");
  }

  @Test
  void homeWorkingDirAndTempAreAbsolute() {
    assertThat(host().home()).isAbsolute();
    assertThat(host().workingDir()).isAbsolute();
    assertThat(host().temp()).isAbsolute();
  }

  @Test
  void systemHasName() {
    assertThat(host().osName()).isNotBlank();
  }

  @Test
  void limitsStateNoNegativeMemory() {
    assertThat(host().limits().memoryUsedBytes().filter(bytes -> bytes < 0)).isEmpty();
    assertThat(host().limits().memoryLimitBytes().filter(bytes -> bytes < 0)).isEmpty();
  }
}
