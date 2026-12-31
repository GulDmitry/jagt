package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import dev.jagt.orchestrator.service.StateService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardStyleguideDialogInsetTest extends BoardPageContext {

  private static final String INSETS =
      "() => [...document.querySelectorAll('figure.state')]"
          + ".filter(frame => frame.querySelector('.dialog-foot'))"
          + ".map(frame => {"
          + " const box = (frame.querySelector('dialog') ?? frame.querySelector('form'))"
          + ".getBoundingClientRect();"
          + " const buttons = frame.querySelectorAll('.dialog-foot button');"
          + " const last = buttons[buttons.length - 1].getBoundingClientRect();"
          + " return `${Math.round(box.bottom - last.bottom)},"
          + "${Math.round(box.right - last.right)}`;"
          + " }).join(' ')";

  @Autowired
  BoardStyleguideDialogInsetTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  @Tag("scenario:board-settings/a-restart-is-due")
  @Tag("scenario:board-settings/any-dialog-of-the-style-book-opens")
  void everyStyleguideDialogKeepsItsLastControlInsideTheDialogInset(Page page) {
    page.navigate("http://localhost:" + getPort() + "/styleguide.html");
    assertThat(page.locator("figure.state #settings-dialog").first()).isVisible();

    Object insets = page.evaluate(INSETS);

    org.assertj.core.api.Assertions.assertThat(insets)
        .isEqualTo("14,16 14,16 14,16 14,16 14,16 14,16");
  }
}
