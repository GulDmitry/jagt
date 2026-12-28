import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

serveFiles({
  "i18n/en.json": {
    "card.cache.cold.tip": "fresh session",
    "card.cache.warm.tip": "warm {left} more",
  },
});
const { badgeTip } = await import("../components/cardfacts.js");

const COLD_AT = 3_600_000;
const FORTY_MINUTES_IN = 2_400_000;
const PAST_COLD_AT = 3_600_001;

/** @param {object} fields */
const task = (fields) => /** @type {never} */ (fields);

test("theBadgeTipSaysHowLongTheSessionStaysWarm whenTheCacheGoesColdLater", () => {
  // scenario: cold-prompts/a-question-waits-while-the-session-is-warm
  const tip = badgeTip(
    task({ coldAt: COLD_AT, hint: "look" }),
    FORTY_MINUTES_IN,
  );

  assert.equal(tip, "look\nwarm 20m more");
});

test("theBadgeTipSaysAnAnswerStartsFresh whenTheCacheWentCold", () => {
  // scenario: cold-prompts/a-question-waits-after-the-cache-went-cold
  const tip = badgeTip(task({ coldAt: COLD_AT, hint: "look" }), PAST_COLD_AT);

  assert.equal(tip, "look\nfresh session");
});

test("theBadgeTipHasNoCacheLine whenTheViewCarriesNoColdTime", () => {
  // scenario: cold-prompts/no-cache-line-without-a-human-move-or-a-lifetime
  const tip = badgeTip(task({ coldAt: 0, hint: "look" }), PAST_COLD_AT);

  assert.equal(tip, "look");
});
