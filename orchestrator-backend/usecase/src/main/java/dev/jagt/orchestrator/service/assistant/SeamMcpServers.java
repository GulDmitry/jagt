package dev.jagt.orchestrator.service.assistant;

import dev.jagt.orchestrator.port.agent.mcp.RequiredMcpServer;
import dev.jagt.orchestrator.port.agent.mcp.RequiredMcpServers;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The tracker's and each project's code host's named server, read from the configured seams. */
@Component
@RequiredArgsConstructor
public class SeamMcpServers implements RequiredMcpServers {

  private final ConfigService configService;

  @Override
  public List<RequiredMcpServer> all() {
    ConfigFile config = configService.load();
    String tracker = config.tracker().mcpServerOrBlank();
    Stream<RequiredMcpServer> tracked =
        tracker.isBlank()
            ? Stream.empty()
            : Stream.of(new RequiredMcpServer(RequiredMcpServer.TRACKER, "", tracker));
    Stream<RequiredMcpServer> hosted =
        config.projects().isEmpty()
            ? Stream.ofNullable(config.outside().codeHostMcpServer())
                .filter(server -> !server.isBlank())
                .map(server -> codeHost("", server.strip()))
            : config.projects().keySet().stream()
                .sorted()
                .flatMap(project ->
                    config
                        .codeHostMcpServerNamed(project)
                        .map(server -> codeHost(project, server))
                        .stream());
    return Stream.concat(tracked, hosted).toList();
  }

  private static RequiredMcpServer codeHost(String project, String server) {
    return new RequiredMcpServer(RequiredMcpServer.CODE_HOST, project, server);
  }
}
