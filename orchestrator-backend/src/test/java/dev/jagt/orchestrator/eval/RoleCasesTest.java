package dev.jagt.orchestrator.eval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoleCasesTest {

  @Test
  void localCasesAreReadAfterTheShippedOnes(@TempDir Path role) throws Exception {
    Files.createDirectories(role.resolve("eval"));
    Files.createDirectories(role.resolve("eval.local"));
    Files.writeString(role.resolve("eval/01-shipped.yml"), "shipped");
    Files.writeString(role.resolve("eval.local/01-local.yml"), "local");
    Files.writeString(role.resolve("eval.local/notes.txt"), "ignored");

    assertThat(
            RoleCases.in(text -> text, List.of(), role.resolve("eval"), role.resolve("eval.local")))
        .containsExactly("shipped", "local");
  }

  @Test
  void roleWithoutLocalCasesReadsOnlyTheShippedOnes(@TempDir Path role) throws Exception {
    Files.createDirectories(role.resolve("eval"));
    Files.writeString(role.resolve("eval/01-shipped.yml"), "shipped");

    assertThat(
            RoleCases.in(text -> text, List.of(), role.resolve("eval"), role.resolve("eval.local")))
        .containsExactly("shipped");
  }

  @Test
  void readsOnlyTheCasesWhoseNumberPrefixIsNamed(@TempDir Path role) throws Exception {
    Files.createDirectories(role.resolve("eval"));
    Files.writeString(role.resolve("eval/30-a.yml"), "thirty");
    Files.writeString(role.resolve("eval/32-b.yml"), "thirty-two");
    Files.writeString(role.resolve("eval/300-c.yml"), "three hundred");

    assertThat(RoleCases.in(text -> text, List.of("30", "32"), role.resolve("eval")))
        .containsExactly("thirty", "thirty-two");
  }

  @Test
  void failsNamingTheOnePrefixThatMatchesNoCaseFile(@TempDir Path role) throws Exception {
    Files.createDirectories(role.resolve("eval"));
    Files.writeString(role.resolve("eval/30-a.yml"), "thirty");

    assertThatThrownBy(() -> RoleCases.in(text -> text, List.of("30", "99"), role.resolve("eval")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("99");
  }
}
