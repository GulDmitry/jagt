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
