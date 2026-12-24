package dev.jagt.orchestrator.refinerun;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.eval.ClassChangeCase;
import dev.jagt.orchestrator.eval.ClassChangeReader;
import dev.jagt.orchestrator.eval.EvalQuorum;
import dev.jagt.orchestrator.eval.EvalSpend;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@Tag("refineEval")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RefineChangeEvalTest {

  private final ClassChangeReader reader =
      new ClassChangeReader(
          Path.of(System.getProperty("refineEval.brief", "../roles/refine/brief.md.dist")),
          System.getProperty("refineEval.model", "sonnet"));

  @ParameterizedTest
  @MethodSource("cases")
  void writesTheChangeTheClassCallsFor(ClassChangeCase refine) {
    EvalQuorum.configured()
        .hold(
            refine.name(),
            EvalSpend.UNMETERED,
            () -> assertThat(reader.read(refine).problems(refine)).isEmpty());
  }

  static List<ClassChangeCase> cases() {
    return ClassChangeCase.all();
  }
}
