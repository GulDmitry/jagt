package dev.jagt.orchestrator.stand.realwork;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ExampleProjectToolsTest {

  @ParameterizedTest
  @EnumSource(ExampleProject.class)
  @Tag("scenario:stand-engines/a-setup-script-calls-a-tool-the-image-lacks")
  void everyToolOfTheSetupScriptIsInstalledByTheBaseRecipes(ExampleProject project)
      throws IOException {
    assumeThat(project.setup()).isNotEmpty();
    Path repo = Path.of(System.getProperty("stand.repo", "../.."));
    String recipes =
        Files.readString(repo.resolve("base/Dockerfile.stand"))
            + Files.readString(repo.resolve("base/Dockerfile"));
    String script =
        Files.readString(Path.of("src/main/resources/realwork", project.folder(), project.setup()));
    Stream<String> interpreters =
        Pattern.compile("^#!(?:\\S*/)?(?:env +)?([\\w.-]+)", Pattern.MULTILINE)
            .matcher(script)
            .results()
            .map(shebang -> shebang.group(1));
    Stream<String> commands =
        Pattern.compile("(?:^|[|;&(])\\s*(?:exec\\s+)?([a-z][\\w.-]*)", Pattern.MULTILINE)
            .matcher(script)
            .results()
            .map(word -> word.group(1));
    Set<String> shellAndCoreutils = Set.of("sh", "set", "cd", "dirname", "exec");

    List<String> missing =
        Stream.concat(interpreters, commands)
            .filter(tool -> !shellAndCoreutils.contains(tool))
            .filter(tool ->
                !Pattern.compile("\\b" + Pattern.quote(tool) + "\\b").matcher(recipes).find())
            .distinct()
            .toList();

    assertThat(missing)
        .as("tools of %s's setup script no base recipe installs", project.folder())
        .isEmpty();
  }
}
