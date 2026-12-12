import { pending } from "./lint-pending.config.js";

export default {
  extends: ["stylelint-config-standard"],
  ignoreFiles: ["node_modules/**", "vendor/**", "coverage/**"],
  overrides: [{ defaultSeverity: "warning", files: pending("css") }],
  rules: {
    "color-hex-alpha": "never",
    "color-named": "never",
    "color-no-hex": null,
    "color-no-invalid-hex": true,
    "declaration-no-important": null,
    "display-notation": "short",
    "font-weight-notation": "numeric",
    "function-linear-gradient-no-nonstandard-direction": true,
    "function-no-unknown": true,
    "function-url-no-scheme-relative": true,
    "no-unknown-animations": true,
    "no-unknown-custom-media": true,
    "no-unknown-custom-properties": null,
    "relative-selector-nesting-notation": "implicit",
    "selector-no-qualifying-type": true,
    "unit-no-unknown": true,
  },
};
