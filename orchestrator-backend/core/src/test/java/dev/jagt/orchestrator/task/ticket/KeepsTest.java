package dev.jagt.orchestrator.task.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class KeepsTest {

  @Tag("scenario:engineering/state-is-read-by-a-newer-minor")
  @ParameterizedTest
  @ValueSource(strings = {"{}", "{\"shelved\":null}", "{\"withheld\":[\"ship\"]}"})
  void keepsWithoutShelvedValueAreNotShelved(String json) {
    Keeps read = new JsonMapper().readValue(json, Keeps.class);

    assertThat(read.shelved()).isFalse();
  }
}
