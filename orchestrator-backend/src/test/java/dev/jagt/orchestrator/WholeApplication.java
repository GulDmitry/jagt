package dev.jagt.orchestrator;

import dev.jagt.orchestrator.eval.ShippedRoot;
import dev.jagt.orchestrator.port.channel.UserNotifier;
import dev.jagt.orchestrator.port.terminal.EditorDriver;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(
    properties = {
      "spring.config.import=",
      "orchestrator.platform=macos",
      "orchestrator.terminal=none",
      "orchestrator.startup-checks=false",
      "orchestrator.usage-limits.enabled=false"
    })
class WholeApplication {

  @MockitoBean private UserNotifier userNotifier;

  @MockitoBean private EditorDriver editorDriver;

  private static final Path ROOT = createRoot();

  private final ApplicationContext context;

  WholeApplication(ApplicationContext context) {
    this.context = context;
  }

  @DynamicPropertySource
  static void keepConfigAndStateOutOfTheDevelopersOwnFiles(DynamicPropertyRegistry registry)
      throws IOException {
    ShippedRoot.configure(registry, ROOT);
  }

  final ApplicationContext context() {
    return context;
  }

  final Path root() {
    return ROOT;
  }

  private static Path createRoot() {
    Path parent = Path.of("build/whole-application").toAbsolutePath();
    try {
      if (Files.isDirectory(parent)) {
        deleteTree(parent);
      }
      Files.createDirectories(parent);
      return Files.createTempDirectory(parent, "root");
    } catch (IOException e) {
      throw new UncheckedIOException("cannot create root under " + parent, e);
    }
  }

  private static void deleteTree(Path folder) throws IOException {
    try (Stream<Path> tree = Files.walk(folder)) {
      tree.sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete);
    }
  }
}
