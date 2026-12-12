import globals from "globals";
import importX from "eslint-plugin-import-x";
import js from "@eslint/js";
import { pending } from "./lint-pending.config.js";

const MAX_COMPLEXITY = 12;
const MAX_PARAMS = 7;
const gatedBefore = new Set([
  ...Object.keys(js.configs.recommended.rules),
  "complexity",
  "max-params",
  "no-restricted-imports",
  "no-restricted-syntax",
]);

export default [
  { ignores: ["node_modules/", "vendor/", "coverage/"] },
  js.configs.all,
  {
    files: ["**/*.js"],
    languageOptions: {
      ecmaVersion: "latest",
      globals: globals.browser,
      sourceType: "module",
    },
    plugins: { "import-x": importX },
    rules: {
      complexity: ["error", MAX_COMPLEXITY],
      "import-x/max-dependencies": ["error", { max: 5 }],
      "import-x/no-cycle": "error",
      "max-params": ["error", MAX_PARAMS],
      "no-inline-comments": [
        "error",
        { ignorePattern: "^\\*\\s*@(type|param)\\b" },
      ],
      "no-restricted-syntax": [
        "error",
        {
          message:
            "A module holds no mutable state: keep it in a const state object.",
          selector:
            ":matches(Program, ExportNamedDeclaration) > VariableDeclaration[kind!='const']",
        },
      ],
      "one-var": ["error", "never"],
    },
  },
  {
    files: ["components/**/*.js", "core/**/*.js"],
    rules: {
      "no-restricted-imports": [
        "error",
        {
          patterns: [
            {
              message:
                "A component or core module reads no ui/ module: what it needs arrives as a prop or an argument.",
              regex: "(^|/)ui/",
            },
          ],
        },
      ],
    },
  },
  { files: ["eslint.config.js"], languageOptions: { globals: globals.node } },
  {
    files: pending("{js,mjs}"),
    rules: Object.fromEntries(
      Object.keys(js.configs.all.rules)
        .filter((rule) => !gatedBefore.has(rule))
        .map((rule) => [rule, "warn"]),
    ),
  },
];
