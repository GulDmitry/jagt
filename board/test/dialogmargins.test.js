import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { test } from "node:test";

test("settingsHeaderSharesTheGearHeaderInset whenBothAreDirectDialogChildren", () => {
  const css = readFileSync(new URL("../app.css", import.meta.url), "utf8");

  const rule = css
    .split("}")
    .find((block) => block.includes("#gear-dialog > header"));

  assert.match(rule ?? "", /#settings-dialog > header/u);
});

test("styleBookDrawsTheSettingsDialog whenTheChromeSectionIsWritten", () => {
  const chrome = readFileSync(
    new URL("../styleguide/chromeSection.js", import.meta.url),
    "utf8",
  );

  assert.match(chrome, /id="settings-dialog"/u);
});

test("styleBookDrawsTheProjectDialog whenTheChromeSectionIsWritten", () => {
  const chrome = readFileSync(
    new URL("../styleguide/chromeSection.js", import.meta.url),
    "utf8",
  );

  assert.match(chrome, /id="project-dialog"/u);
});

test("legendDrawsTheWithheldVerbInsideActions whenTheRowIsWritten", () => {
  const legend = readFileSync(
    new URL("../ui/legend/card.js", import.meta.url),
    "utf8",
  );

  assert.match(
    legend,
    /make\("span", "actions", "", make\("button", "withheld"/u,
  );
});
