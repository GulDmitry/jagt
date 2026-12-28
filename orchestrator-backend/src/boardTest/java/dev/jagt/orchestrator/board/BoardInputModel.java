package dev.jagt.orchestrator.board;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

abstract class BoardInputModel extends BoardServicesModel {

  void ask(Page asking, String question) {
    asking.keyboard().press("Control+k");
    asking.locator("#ask").fill(question);
    asking.locator("#ask").press("Enter");
  }

  Locator button(Page within, String name) {
    return within.getByRole(
        AriaRole.BUTTON, new Page.GetByRoleOptions().setName(name).setExact(true));
  }
}
