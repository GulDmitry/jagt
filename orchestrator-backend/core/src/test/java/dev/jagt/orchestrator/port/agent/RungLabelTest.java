package dev.jagt.orchestrator.port.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RungLabelTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      nullValues = "-",
      textBlock =
          """
          claude | sonnet | high | claude | sonnet at high
          codex  | gpt    | -    | claude | codex gpt
          -      | -      | -    | claude | the CLI's default
          """)
  void namesTheCliOnlyWhereItIsNotTheStartOne(
      String cli, String model, String effort, String startCli, String label) {
    assertThat(new Rung(cli, model, effort).label(startCli)).isEqualTo(label);
  }
}
