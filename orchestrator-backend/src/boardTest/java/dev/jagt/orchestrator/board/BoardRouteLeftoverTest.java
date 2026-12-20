package dev.jagt.orchestrator.board;

import static org.assertj.core.api.Assertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(BoardBrowser.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BoardRouteLeftoverTest {

  private HttpServer server;

  @BeforeAll
  void startServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    server.createContext(
        "/",
        exchange -> {
          exchange.sendResponseHeaders(204, -1);
          exchange.close();
        });
    server.start();
  }

  @AfterAll
  void stopServer() {
    server.stop(0);
  }

  @Test
  @Order(1)
  void endsWhileItsRouteKeepsReceivingRequests(Page page) {
    page.route("**/ping", Route::fetch);
    page.setContent("<p>first</p>");
    page.evaluate(
        "url => { setInterval(() => fetch(url), 1); }",
        "http://localhost:" + server.getAddress().getPort() + "/ping");

    assertThat(page.locator("p").textContent()).isEqualTo("first");
  }

  @Test
  @Order(2)
  void callsOfTheNextTestPassWhenTheTestBeforeLeftItsRouteReceivingRequests(Page page) {
    page.setContent("<p>second</p>");

    assertThat(page.locator("p").textContent()).isEqualTo("second");
  }
}
