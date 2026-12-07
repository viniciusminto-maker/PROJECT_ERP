// https://docs.expo.dev/guides/using-eslint/
const { defineConfig } = require('eslint/config');
const expoConfig = require('eslint-config-expo/flat');

module.exports = defineConfig([
  expoConfig,
  {
    ignores: ['dist/*'],
  },
  {
    // enums are written as `const X = {...} as const` + `type X`, which this rule flags; TypeScript already rejects
    // real redeclarations
    rules: { '@typescript-eslint/no-redeclare': 'off' },
  },
]);
