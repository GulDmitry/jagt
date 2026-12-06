package dev.jagt.orchestrator.service.log;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class BoardUrl {

  private final String root;
  private final String host;

  public BoardUrl(
      @Value("${server.port}") String port, @Value("${server.publicUrl:}") String publicUrl) {
    String given = publicUrl.trim();
    root = given.isEmpty() ? "http://localhost:" + port.trim() : given.replaceAll("/+$", "");
    host = hostOf(root);
  }

  private static String hostOf(String url) {
    try {
      String host = URI.create(url).getHost();
      return host == null ? "" : host;
    } catch (IllegalArgumentException _) {
      return "";
    }
  }

  public String root() {
    return root;
  }

  public String host() {
    return host;
  }

  public boolean reachedByName() {
    return !host.isEmpty() && !Loopback.of(host);
  }

  public String ofTask(String taskId) {
    return root + "/?task=" + URLEncoder.encode(taskId, StandardCharsets.UTF_8);
  }
}
