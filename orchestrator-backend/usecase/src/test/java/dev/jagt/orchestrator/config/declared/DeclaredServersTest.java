package dev.jagt.orchestrator.config.declared;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DeclaredServersTest {

  @TempDir private Path root;

  @Test
  void namesEveryServerOfAnInlineDeclaration() {
    Reading<List<String>> servers =
        DeclaredServers.of("{\"mcpServers\":{\"browser\":{},\"wiki\":{}}}");

    assertThat(servers).isEqualTo(new Reading.Read<>(List.of("browser", "wiki")));
  }

  @Test
  void namesEveryServerOfDeclarationFile() throws IOException {
    Path file = root.resolve("mcp.json");
    Files.writeString(file, "{\"mcpServers\":{\"browser\":{}}}");

    assertThat(DeclaredServers.of(file.toString()))
        .isEqualTo(new Reading.Read<>(List.of("browser")));
  }

  @Test
  void namesNoServerOfDeclarationHoldingNone() {
    assertThat(DeclaredServers.of("{}")).isEqualTo(new Reading.Read<>(List.of()));
  }

  @Test
  void isUnreadableWhereTheFileIsMissing() {
    assertThat(DeclaredServers.of(root.resolve("gone.json").toString()))
        .isInstanceOf(Reading.Unreadable.class);
  }

  @Test
  void isUnreadableWhereTheJsonIsBroken() {
    assertThat(DeclaredServers.of("{not json")).isInstanceOf(Reading.Unreadable.class);
  }
}
