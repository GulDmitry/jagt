package dev.jagt.orchestrator.board;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import java.util.Objects;

final class DialogsModel {

  private DialogsModel() {}

  static String dismissedQuestion(Page page) {
    Locator question = page.locator("dialog[open] form p");
    String asked = Objects.requireNonNull(question.textContent());
    page.locator("dialog[open]")
        .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Close"))
        .click();
    return asked;
  }
}
