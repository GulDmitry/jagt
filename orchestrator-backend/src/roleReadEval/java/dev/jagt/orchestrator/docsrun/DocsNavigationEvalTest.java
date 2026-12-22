package dev.jagt.orchestrator.docsrun;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.eval.DocsCase;
import dev.jagt.orchestrator.eval.DocsCases;
import dev.jagt.orchestrator.eval.DocsClone;
import dev.jagt.orchestrator.eval.DocsReader;
import dev.jagt.orchestrator.eval.EvalQuorum;
import dev.jagt.orchestrator.eval.EvalSpend;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@Tag("docsEval")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DocsNavigationEvalTest {

  private final DocsClone clone = DocsClone.of(Path.of(".."));
  private final DocsReader reader =
      new DocsReader(clone.root(), System.getProperty("docsEval.model", "haiku"));

  @AfterAll
  void removeClone() throws IOException {
    clone.close();
  }

  @ParameterizedTest
  @MethodSource("cases")
  void opensTheFilesTheTaskNeeds(DocsCase docs) {
    EvalQuorum.configured()
        .hold(
            docs.name(),
            EvalSpend.UNMETERED,
            () -> assertThat(reader.open(docs).paths()).containsAll(docs.opens()));
  }

  static List<DocsCase> cases() {
    return DocsCases.all();
  }
}
