package dev.jagt.orchestrator.adapter.host;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ClassPathJarTest {

  @Test
  void findsTheJarTheProcessWasStartedFrom(@TempDir Path dir) throws IOException {
    Path jar = Files.writeString(dir.resolve("jagt.jar"), "build");

    assertThat(ClassPathJar.of(jar.toString(), Files::isRegularFile)).isEqualTo(jar);
  }

  @Test
  void findsNoJarWhenSomethingElseIsOnTheClassPathToo(@TempDir Path dir) throws IOException {
    Path jar = Files.writeString(dir.resolve("jagt.jar"), "build");

    assertThat(ClassPathJar.of(jar + File.pathSeparator + "other.jar", Files::isRegularFile))
        .isNull();
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"does-not-exist.jar", "classes"})
  void findsNoJarWhenTheClassPathNamesNoFile(String classPath) {
    assertThat(ClassPathJar.of(classPath, Files::isRegularFile)).isNull();
  }
}
