package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NoCauseTest {

  @ParameterizedTest
  @ValueSource(strings = {"", "  ", "none", "None.", " N/A ", "null", "no", "-"})
  void saysThereIsNothingForBlankTextAndForTheWordsOfNone(String written) {
    assertThat(NoCause.says(written)).isTrue();
    assertThat(NoCause.orBlank(written)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"git show was refused", "none of the files opened", "no usage block"})
  void keepsTextThatNamesTheFailure(String written) {
    assertThat(NoCause.says(written)).isFalse();
    assertThat(NoCause.orBlank(written)).isEqualTo(written);
  }
}
