import { configPresets } from "html-validate";
import { pending } from "./lint-pending.config.js";

const asSeverity = (preset) => {
    const severity = (pending("html").includes("*.html") && "warn") || "error";
    return Object.fromEntries(
      Object.entries(preset).map(([rule, level]) => {
        const [, ...options] = [level].flat();
        return [rule, (level === "off" && level) || [severity, ...options]];
      }),
    );
  },
  rules = {
    "allowed-links": "error",
    "attr-pattern": "error",
    "attr-quotes": "off",
    "class-pattern": "error",
    "deprecated-class": "error",
    "doctype-style": "off",
    "heading-level": "error",
    "id-pattern": "error",
    "input-missing-label": "error",
    "missing-doctype": "error",
    "name-pattern": "error",
    "no-missing-references": "error",
    "no-style-tag": "error",
    "no-unknown-attributes": "error",
    "no-unknown-elements": "error",
    "require-csp-nonce": "off",
    "require-sri": "off",
    "svg-focusable": "error",
    "void-style": "off",
  };

export default {
  extends: ["html-validate:recommended"],
  rules: {
    ...asSeverity(configPresets["html-validate:recommended"].rules),
    ...asSeverity(rules),
  },
};
