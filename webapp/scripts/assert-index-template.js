#!/usr/bin/env node
/**
 * Guard against Webpack 5.110+ HTML minify mangling server-side Mustache in
 * templates/index.html (inline <script> is otherwise run through the JS minimizer).
 *
 * Run after a production `webpack` build that emits target/classes/templates/index.html.
 */
const fs = require('fs');
const path = require('path');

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

const html = fs.readFileSync(indexPath, 'utf8');

const requiredSnippets = [
  'APP_CONFIG = {{{appConfig}}};',
  "CSRF_TOKEN = '{{csrfToken}}';",
  'lang="{{locale}}"',
  '{{contextPath}}',
];

const missing = requiredSnippets.filter((snippet) => !html.includes(snippet));

if (missing.length > 0) {
  console.error(
    'assert-index-template: Mustache placeholders were mangled or removed ' +
      'from the built index.html (HTML minify must stay disabled for this template):\n' +
      missing.map((s) => `  - missing: ${s}`).join('\n')
  );
  process.exit(1);
}

console.log(
  'assert-index-template: Mustache placeholders preserved in built index.html'
);
