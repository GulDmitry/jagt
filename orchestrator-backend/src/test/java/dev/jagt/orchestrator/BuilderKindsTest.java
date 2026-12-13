package dev.jagt.orchestrator;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BuilderKindsTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "class FakeWorld {}|true",
        "class FakeWorld extends Object {}|true",
        "record FakeWorld(int a) {}|true",
        "class FakeTask implements Runnable { public void run() {} }|false",
        "class FakeWait extends Thread {}|false"
      })
  void violatesWhenTopLevelFakeFakesNothingButObject(
      String source, boolean violated, @TempDir Path out) throws IOException {
    String name = source.split(" ", 3)[1];
    Path file = out.resolve(name + ".java");
    Files.writeString(file, source);
    ToolProvider.getSystemJavaCompiler()
        .run(null, null, null, "-d", out.toString(), file.toString());

    var result =
        classes()
            .that(SuiteKinds.areTopLevelInTestSet())
            .should(BuilderKinds.beTestBuilderFakeOrScanner())
            .evaluate(new ClassFileImporter().importPath(out));

    assertThat(result.hasViolation()).isEqualTo(violated);
  }
}
