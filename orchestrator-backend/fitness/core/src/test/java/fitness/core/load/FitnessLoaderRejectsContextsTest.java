package fitness.core.load;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import fitness.core.FakeEngine;
import fitness.core.FitnessConfigException;
import fitness.core.Reason;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import technical.maintainability.analysability.FakeFitness;

class FitnessLoaderRejectsContextsTest {

  static Stream<Arguments> causes() {
    return Stream.of(
        Arguments.of(
            "a home with a key outside kind, packages and capabilities",
            "schema: 1\nproject: { contexts: { a: { kind: core, packages: [x..], "
                + "capabilities: [c], extra: 1 } } }",
            Reason.UNKNOWN_KEY,
            "project.contexts.a.extra"),
        Arguments.of(
            "a home that is no map",
            "schema: 1\nproject: { contexts: { a: core } }",
            Reason.WRONG_TYPE,
            "project.contexts.a"),
        Arguments.of(
            "a home without a kind",
            "schema: 1\nproject: { contexts: { a: { packages: [x..] } } }",
            Reason.MISSING_KEY,
            "project.contexts.a.kind"),
        Arguments.of(
            "a home of a kind outside the six",
            "schema: 1\nproject: { contexts: { a: { kind: shared } } }",
            Reason.WRONG_TYPE,
            "project.contexts.a.kind"),
        Arguments.of(
            "a home whose packages are no list",
            "schema: 1\nproject: { contexts: { a: { kind: core, packages: x } } }",
            Reason.WRONG_TYPE,
            "project.contexts.a.packages"),
        Arguments.of(
            "a home with a blank capability",
            "schema: 1\nproject: { contexts: { a: { kind: core, capabilities: [' '] } } }",
            Reason.WRONG_TYPE,
            "project.contexts.a.capabilities"));
  }

  @ParameterizedTest(name = "rejects {0}")
  @MethodSource("causes")
  @Tag("scenario:fitness/a-home-holds-a-key-outside-its-three")
  @Tag("scenario:fitness/a-home-lacks-its-kind-or-names-an-unknown-one")
  @Tag("scenario:fitness/a-pattern-list-holds-a-blank-pattern-or-a-wrong-type")
  void rejectsMalformedHome(String cause, String yaml, Reason reason, String key) {
    FitnessLoader loader = new FitnessLoader(List.of(new FakeEngine()), List.of(new FakeFitness()));

    FitnessConfigException thrown =
        catchThrowableOfType(FitnessConfigException.class, () -> loader.parse(yaml, Path.of(".")));

    assertThat(thrown)
        .extracting(FitnessConfigException::reason, FitnessConfigException::key)
        .containsExactly(reason, key);
  }
}
