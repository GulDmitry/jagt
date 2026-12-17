import { resized, streamUrl, typed } from "../terminal/stream.js";
import assert from "node:assert/strict";
import { test } from "node:test";

test("streamUrl asks for a task's window over ws on http, with the screen's size", () => {
  assert.equal(
    streamUrl(
      { host: "localhost:8290", protocol: "http:" },
      { task: "ABC-42" },
      { cols: 120, rows: 30 },
    ),
    "ws://localhost:8290/api/windows/stream?task=ABC-42&cols=120&rows=30",
  );
});

test("streamUrl asks for an opened window by name over wss on https", () => {
  assert.equal(
    streamUrl(
      { host: "jagt.example", protocol: "https:" },
      { name: "login", task: "ABC-42" },
      { cols: 80, rows: 24 },
    ),
    "wss://jagt.example/api/windows/stream?name=login&cols=80&rows=24",
  );
});

test("typed sends what was typed as one data frame, escapes kept", () => {
  assert.deepEqual(JSON.parse(typed("ls\r\u001b[A")), {
    data: "ls\r\u001b[A",
    type: "data",
  });
});

test("resized sends the screen's columns and rows", () => {
  assert.deepEqual(JSON.parse(resized({ cols: 100, rows: 40 })), {
    cols: 100,
    rows: 40,
    type: "resize",
  });
});

test("streamUrl asks for an empty task when the target names neither", () => {
  assert.equal(
    streamUrl(
      { host: "localhost:8290", protocol: "http:" },
      {},
      { cols: 80, rows: 24 },
    ),
    "ws://localhost:8290/api/windows/stream?task=&cols=80&rows=24",
  );
});
