import js from "@eslint/js";
import importX from "eslint-plugin-import-x";
import globals from "globals";
import { pending } from "./lint-pending.config.js";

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
      sourceType: "module",
      globals: globals.browser,
    },
    plugins: { "import-x": importX },
    rules: {
      complexity: ["error", 12],
      "no-inline-comments": [
        "error",
        { ignorePattern: "^\\*\\s*@(type|param)\\b" },
      ],
      "one-var": ["error", "never"],
      "max-params": ["error", 7],
      "import-x/no-cycle": "error",
      "import-x/max-dependencies": ["error", { max: 5 }],
      "no-restricted-syntax": [
        "error",
        {
          selector:
            ":matches(Program, ExportNamedDeclaration) > VariableDeclaration[kind!='const']",
          message:
            "A module holds no mutable state: keep it in a const state object.",
        },
      ],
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
              regex: "(^|/)ui/",
              message:
                "A component or core module reads no ui/ module: what it needs arrives as a prop or an argument.",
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
