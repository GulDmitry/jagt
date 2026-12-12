import c8 from "./.c8rc.json" with { type: "json" };

export default {
  cleanTempDir: true,
  commandRunner: { command: 'node --test "test/**/*.test.js"' },
  coverageAnalysis: "off",
  mutate: c8.include,
  reporters: ["clear-text"],
  tempDirName: ".stryker-tmp",
  testRunner: "command",
  thresholds: { break: 95, high: 80, low: 60 },
};
