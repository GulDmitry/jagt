package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import dev.jagt.orchestrator.service.StateService;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardBriefChipTest extends BoardPageContext {

  @Autowired
  BoardBriefChipTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  @Tag("scenario:judgement-resilience/an-edited-brief-is-flagged")
  void theHeaderNamesTheBriefFileEditedAndSaysNoEvalCoversIt(Page page) {
    page.route(
        "**/api/tasks",
        route -> {
          APIResponse real = route.fetch();
          String chip =
              "\"chips\":[{\"key\":\"brief-edited\",\"kind\":\"NOTE\","
                  + "\"detail\":\"roles/master/brief.md\"},";
          route.fulfill(
              new Route.FulfillOptions()
                  .setResponse(real)
                  .setBody(real.text().replaceFirst("\"chips\":\\[(?!\\])", chip)));
        });

    page.navigate("http://localhost:" + getPort() + "/");

    assertThat(page.locator("#role-chips [data-key=brief-edited]"))
        .hasText("brief edited, no evals");
    assertThat(page.locator("#role-chips [data-key=brief-edited]"))
        .hasAttribute("data-tip", Pattern.compile("roles/master/brief\\.md"));
  }
}
