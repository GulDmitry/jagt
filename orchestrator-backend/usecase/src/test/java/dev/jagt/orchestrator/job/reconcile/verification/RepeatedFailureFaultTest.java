package dev.jagt.orchestrator.job.reconcile.verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.reconcile.verification.RepeatedFailure.EnvironmentFault;
import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class RepeatedFailureFaultTest {

  static Stream<Arguments> faults() {
    return Stream.of(
        argumentSet(
            "database not reset",
            "FlywayValidateException: Detected failed migration to version 7",
            EnvironmentFault.DATABASE_STATE),
        argumentSet(
            "stack missing",
            "java.net.ConnectException: Connection refused: localhost:5432",
            EnvironmentFault.STACK_DOWN),
        argumentSet(
            "variable unset",
            "Could not resolve placeholder 'API_URL' in value \"${API_URL}\"",
            EnvironmentFault.CI_VARIABLE),
        argumentSet(
            "registry refused",
            "npm ERR! 401 Unauthorized - GET https://registry.example/pkg",
            EnvironmentFault.REGISTRY));
  }

  private final WorktreeContainers containers = mock(WorktreeContainers.class);

  @ParameterizedTest
  @MethodSource("faults")
  void namesTheFaultTheOutputSays(String output, EnvironmentFault expected) {
    assertThat(EnvironmentFault.in(output, containers)).contains(expected);
  }

  @ParameterizedTest
  @MethodSource("faults")
  void questionNamesTheFixOfEachFault(String output, EnvironmentFault fault) {
    assertThat(fault.question("`./gradlew test`", containers))
        .contains("Fix: ")
        .contains("`./gradlew test`")
        .endsWith(", then lift.");
  }

  @Test
  void namesStackDownWhereTheContainerRuntimeSaysItIsNotRunning() {
    when(containers.runtimeDown("daemon not running")).thenReturn(true);

    assertThat(EnvironmentFault.in("daemon not running", containers))
        .contains(EnvironmentFault.STACK_DOWN);
  }

  @Test
  void quotesTheHostsStartCommandAsTheExampleOfStartingTheStack() {
    when(containers.startCommand()).thenReturn(Optional.of("stack up --wait"));

    assertThat(EnvironmentFault.STACK_DOWN.question("`./check`", containers))
        .contains("start the stack the verify command needs (for example `stack up --wait`)");
  }

  @Test
  void namesNoFaultOfAnAssertionFailure() {
    assertThat(
            EnvironmentFault.in("PayTest > refuses() FAILED\n  expected: 3 but was: 4", containers))
        .isEmpty();
  }
}
