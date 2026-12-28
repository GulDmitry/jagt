package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.port.PortFailure;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GivenFilesTest {

  @TempDir private Path checkout;

  @ParameterizedTest
  @ValueSource(strings = {"/etc/passwd", "../outside.txt", "a/../../outside.txt", "."})
  void refusesFileLeavingTheRepository(String name) {
    assertThatThrownBy(() -> new GivenFiles(Map.of(name, "x"))).isInstanceOf(PortFailure.class);
  }

  @Test
  void namesEveryFileGiven() {
    GivenFiles given = new GivenFiles(Map.of("a.txt", "1", "dir/b.txt", "2"));

    assertThat(given.names()).containsExactlyInAnyOrder("a.txt", "dir/b.txt");
  }

  @Test
  void writesEachFileUnderItsPathInTheCheckout() throws Exception {
    GivenFiles given = new GivenFiles(Map.of("a.txt", "one", "dir/deep/b.txt", "two"));

    given.writeInto(checkout);

    assertThat(Files.readString(checkout.resolve("a.txt"))).isEqualTo("one");
    assertThat(Files.readString(checkout.resolve("dir/deep/b.txt"))).isEqualTo("two");
  }
}
