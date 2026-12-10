#!/usr/bin/env node
/**
 * Guard against Webpack 5.110+ HTML minify mangling server-side Mustache in
 * templates/index.html (inline <script> is otherwise run through the JS minimizer).
 *
 * Run after a production `webpack` build that emits target/classes/templates/index.html.
 * Tokens are taken from the source template so this stays in sync automatically.
 */
const fs = require('fs');
const path = require('path');

const srcPath = path.resolve(
  __dirname,
  '../src/main/resources/templates/index.html'
);
const indexPath = path.resolve(
  __dirname,
  '../target/classes/templates/index.html'
);

if (!fs.existsSync(indexPath)) {
  console.error(
    `assert-index-template: missing built template at ${indexPath}\n` +
      'Run a production webpack build first (npm run build).'
  );
  process.exit(1);
}

if (!fs.existsSync(srcPath)) {
  console.error(`assert-index-template: missing source template at ${srcPath}`);
  process.exit(1);
}

const source = fs.readFileSync(srcPath, 'utf8');
const html = fs.readFileSync(indexPath, 'utf8');

// Match Mustache {{token}} and {{{token}}} from the source template.
const required = [
  ...new Set(source.match(/\{\{\{?[^}]+\}?\}\}/g) || []),
];

if (required.length === 0) {
  console.error(
    'assert-index-template: source template has no Mustache tokens to check'
  );
  process.exit(1);
}

const missing = required.filter((token) => !html.includes(token));

if (missing.length > 0) {
  console.error(
    'assert-index-template: Mustache placeholders were mangled or removed ' +
      'from the built index.html (HTML minify must stay disabled for this template):\n' +
      missing.map((s) => `  - missing: ${s}`).join('\n')
  );
  process.exit(1);
}

console.log(
  `assert-index-template: ${required.length} Mustache token(s) preserved in built index.html`
);
