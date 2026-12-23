package dev.jagt.orchestrator.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class UsageLimitsPropertiesPerTaskTest {

  private final UsageLimitsProperties.PerTask limits =
      new UsageLimitsProperties.PerTask(1_000_000L, 5.0, Duration.ofHours(3));

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      value = {
        "tokens past the limit|1200000|1.00|10|tokens: 1200000 spent, limit 1000000",
        "cost past the limit|10|5.10|10|cost: 5.10 USD spent, limit 5.00 USD",
        "wall clock past the limit|10|1.00|190|wall clock: 190 min spent, limit 180 min",
        "every limit past|1000001|5.01|181|tokens: 1000001 spent, limit 1000000; cost: 5.01 USD"
            + " spent, limit 5.00 USD; wall clock: 181 min spent, limit 180 min"
      })
  void namesWhatIsSpentAgainstEachLimitPassed(
      String name, long tokens, double costUsd, long minutes, String evidence) {
    assertThat(limits.breach(tokens, costUsd, Duration.ofMinutes(minutes))).contains(evidence);
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      value = {"exactly at every limit|1000000|5.00|180", "far under every limit|1|0.01|1"})
  void passesNothingWhereTheTaskIsAtOrUnderEveryLimit(
      String name, long tokens, double costUsd, long minutes) {
    assertThat(limits.breach(tokens, costUsd, Duration.ofMinutes(minutes))).isEmpty();
  }

  @Test
  void neverReachesTokensOrWallClockWhereOnlyCostIsSet() {
    UsageLimitsProperties.PerTask onlyCost = new UsageLimitsProperties.PerTask(null, 5.0, null);

    assertThat(onlyCost.breach(999_999_999L, 5.10, Duration.ofDays(30)))
        .contains("cost: 5.10 USD spent, limit 5.00 USD");
  }

  @Test
  void neverReachesCostOrWallClockWhereOnlyTokensAreSet() {
    UsageLimitsProperties.PerTask onlyTokens =
        new UsageLimitsProperties.PerTask(1_000_000L, null, null);

    assertThat(onlyTokens.breach(1_200_000L, 9999.0, Duration.ofDays(30)))
        .contains("tokens: 1200000 spent, limit 1000000");
  }

  @Test
  void passesNothingWhereNoLimitIsSet() {
    assertThat(
            UsageLimitsProperties.PerTask.unset().breach(999_999_999L, 9999.0, Duration.ofDays(30)))
        .isEmpty();
  }
}
