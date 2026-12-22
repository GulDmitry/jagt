import assert from "node:assert/strict";
import { serveFiles } from "./fakefetch.js";
import { test } from "node:test";

serveFiles({
  "i18n/en.json": {
    due: "due",
    "header.reach.clears": "the next read that succeeds clears this",
    "header.reach.fix": "fix: {fix}",
    "header.reach.next": "next read to probe: {next}",
    "header.reach.row": "{project} · {driver} · {host}",
    "header.reach.variable":
      "credential read from {variable} at start, so a restart applies the renewed value",
  },
});
const NOON = Date.parse("2026-11-17T12:00:00Z");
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

test("theNextProbeIsCounted whenItIsScheduled", (context) => {
  context.mock.timers.enable({ apis: ["Date"], now: NOON });
  const text = reachText([
    {
      fix: [],
      retryAt: NOON + TEN_MINUTES,
      said: "model unreadable: a.example.invalid",
    },
  ]);

  assert.match(text, /\nnext read to probe: 10m\n/u);
});

test("theNextProbeIsDue whenItsTimeHasPassed", (context) => {
  context.mock.timers.enable({ apis: ["Date"], now: NOON });
  const text = reachText([
    {
      fix: [],
      retryAt: NOON - ONE_SECOND,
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

test("eachRowNamesProjectSeamAndHost whenTwoProjectsLoseReaches", () => {
  const text = reachText([
    {
      driver: "glab",
      fix: ["glab", "auth", "login"],
      host: "a.example.invalid",
      said: "token rejected",
      scope: { need: "NEEDED", project: "alpha", variable: "" },
    },
    {
      driver: "npm",
      fix: [],
      host: "b.example.invalid",
      said: "registry refused",
      scope: { need: "OPTIONAL", project: "beta", variable: "" },
    },
  ]);

  assert.equal(
    text,
    "alpha · glab · a.example.invalid\ntoken rejected\nfix: glab auth login\n" +
      "beta · npm · b.example.invalid\nregistry refused\nthe next read that succeeds clears this",
  );
});

test("theVariableIsNamed whenTheCredentialCameFromTheEnvironment", () => {
  const text = reachText([
    {
      driver: "glab",
      fix: [],
      host: "a.example.invalid",
      said: "token rejected",
      scope: { need: "NEEDED", project: "alpha", variable: "EXAMPLE_TOKEN" },
    },
  ]);

  assert.match(
    text,
    /\ncredential read from EXAMPLE_TOKEN at start, so a restart applies the renewed value\n/u,
  );
});
