import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

serveFiles({
  "i18n/en.json": {
    due: "due",
    "header.reach.clears": "the next read that succeeds clears this",
    "header.reach.fix": "fix: {fix}",
    "header.reach.next": "next read to probe: {next}",
  },
});
const TEN_MINUTES = 600_000;
const ONE_SECOND = 1000;
const { reachText } = await import("../core/reachtext.js");

test("theFullErrorIsOneText whenOneReachIsLostWithItsFix", () => {
  const text = reachText([
    { fix: ["claude", "mcp", "login"], said: "MCP server down: example" },
  ]);

  assert.equal(
    text,
    "MCP server down: example\nfix: claude mcp login\nthe next read that succeeds clears this",
  );
});

test("theNextProbeIsCounted whenItIsScheduled", () => {
  const text = reachText([
    {
      fix: [],
      retryAt: Date.now() + TEN_MINUTES,
      said: "model unreadable: a.example.invalid",
    },
  ]);

  assert.match(text, /\nnext read to probe: 10m\n/u);
});

test("theNextProbeIsDue whenItsTimeHasPassed", () => {
  const text = reachText([
    {
      fix: [],
      retryAt: Date.now() - ONE_SECOND,
      said: "model unreadable: a.example.invalid",
    },
  ]);

  assert.match(text, /\nnext read to probe: due\n/u);
});

test("everyLostReachIsInTheText whenTwoAreLost", () => {
  const text = reachText([
    { fix: [], said: "feed unreadable: a.example.invalid" },
    { fix: [], said: "CLI signed out: b.example.invalid" },
  ]);

  assert.equal(
    text,
    "feed unreadable: a.example.invalid\nCLI signed out: b.example.invalid\nthe next read that succeeds clears this",
  );
});
