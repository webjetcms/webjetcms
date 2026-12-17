#!/usr/bin/env node

const path = require('path');
const fg = require('fast-glob');

let replaceInFileFn;

async function getReplaceInFile() {
  if (!replaceInFileFn) {
    const module = await import('replace-in-file');
    replaceInFileFn = module.replaceInFile;
  }

  return replaceInFileFn;
}

/**
 * Add new replacement rules here.
 * from can be a string or RegExp, to can be a string or function. Both also accept paired arrays.
 * files is optional; when omitted, DEFAULT_FILES is used.
 */
const DEFAULT_FILES = ['cs/**/*.md', 'en/**/*.md'];

// Deepmark expands $` to the preceding text when restoring inline code.
// Return literal dollar signs from callbacks so replace() doesn't expand them again.
const proxyFixes = [
  { from: /(`\^` (?:and|a) )`.*\1\./g, to: (_, prefix) => prefix + '`$`.' },
  {
    from: /^- `(\^?\/url-adresa\/)- +([^`\r\n]+)` +\/url-adresa\/`/gm,
    to: (_, rule, description) => '- `' + rule + '$` ' + description + '`/url-adresa/`',
  },
  { from: /`\.jsp- ` \/url-adresa\/-.+\.$/gm, to: () => '`.jsp$`.' },
  { from: /`\^\/local\/item- .+?(?= → `\/remote\/report-item`)/g, to: () => '`^/local/item$`' },
  { from: /^(- [^`\r\n]+)`\1\)/gm, to: (_, prefix) => prefix + '`$`)' },
  { from: /`\^\/poistenie\/[^`\r\n]+` ProxyByHttpClient4`.*\.$/gm, to: () => '`^/poistenie/$`.' },
  { from: 'Exact and trailing-address matching rules', to: 'Exact and suffix rules' },
  {
    from: /`\/url-adresa\/` - \u200b*will be used for pages starting with the specified URL address, e\.g\. also for/g,
    to: '`/url-adresa/` matches all paths under that prefix, including',
  },
  {
    from: /`\/url-adresa\/` - \u200b*použije se pro stránky začínající na uvedenou URL adresu, například\. i pro/g,
    to: '`/url-adresa/` platí pro všechny cesty začínající tímto prefixem, například',
  },
];

const fixes = [
  {
    from: /\/src\/main\/java\/(cs|en)\/iway\//g,
    to: '/src/main/java/sk/iway/',
  },
  {
    from: 'manuals/WebJET_pro_administratorů.docx',
    to: 'manuals/WebJET_pre_administratorov.docx'
  },
  {
    from: 'manuals/WebJET_pro_redaktorů.docx',
    to: 'manuals/WebJET_pre_redaktorov.docx'
  },
  { from: 'Zpráva indexovaných dat', to: 'Správa indexovaných dat' },
  {
    comment: 'English section links',
    files: ['en/CHANGELOG-2026.md', 'en/install/versions.md', 'en/install/setup/README.md'],
    from: ['#check-maps-before-updating)', '#setup-mode-activation)', '#card-notification)'],
    to: ['#check-mappings-before-updating)', '#activating-setup-mode)', '#notification-tab)'],
  },
  {
    comment: 'DocDetailsContentExtractor source link',
    files: ['cs/custom-apps/apps/rag/semantic-search/README.md', 'en/custom-apps/apps/rag/semantic-search/README.md'],
    from: ['[DocDetailsContentExtractor](../../../../../src/main', '/DocDetailsContentExtractor. '],
    to: ['[DocDetailsContentExtractor](../../../../../../src/main', '/DocDetailsContentExtractor.java). '],
  },
  {
    comment: 'FFmpeg and ImageMagick filename characters',
    files: ['en/CHANGELOG-2026.md'],
    from: /a hyphen or a (?:semicolon|dot)(?=.*\(#459\))/g,
    to: 'an en dash or a middle dot',
  },
  {
    comment: 'Load balancer HTTP headers',
    files: ['en/install/setup/README.md'],
    from: [/^\| `Guest` \|/gm, /^\| `X-Forwarded-Because` \|/gm],
    to: ['| `Host` |', '| `X-Forwarded-Proto` |'],
  },
  {
    comment: 'Proxy URL matching rules',
    files: ['cs/redactor/apps/proxy/README.md', 'en/redactor/apps/proxy/README.md'],
    from: proxyFixes.map(fix => fix.from),
    to: proxyFixes.map(fix => fix.to),
  },
];

async function applyFix(fix) {
  const replaceInFile = await getReplaceInFile();
  const filePatterns = Array.isArray(fix.files) ? fix.files : DEFAULT_FILES;
  const files = await fg(filePatterns, {
    cwd: __dirname,
    absolute: true,
    onlyFiles: true,
  });

  const ruleLabel = typeof fix.comment === 'string' && fix.comment.length > 0
    ? fix.comment
    : String(fix.from);

  if (files.length === 0) {
    console.log(`- ${ruleLabel}: no matching files`);
    return { filesChanged: 0 };
  }

  const results = await replaceInFile({
    files,
    from: fix.from,
    to: fix.to,
    countMatches: true,
  });

  let filesChanged = 0;
  let replacements = 0;

  for (const result of results) {
    if (result.hasChanged) {
      filesChanged += 1;
    }
    if (typeof result.numMatches === 'number') {
      replacements += result.numMatches;
    }
  }

  if (replacements === 0) {
    console.log(`- ${ruleLabel}: no changes`);
    return { filesChanged, replacements };
  }

  console.log(`- ${ruleLabel}: ${replacements} replacements in ${filesChanged} files`);
  return { filesChanged, replacements };
}

async function run() {
  console.log('Running post-translation fixes...');

  let totalFilesChanged = 0;
  let totalReplacements = 0;

  for (const fix of fixes) {
    const { filesChanged, replacements } = await applyFix(fix);
    totalFilesChanged += filesChanged;
    totalReplacements += replacements || 0;
  }

  console.log(
    `Done. Total replacements: ${totalReplacements}, files changed: ${totalFilesChanged}`
  );
}

run().catch((error) => {
  const relativePath = path.relative(process.cwd(), __filename);
  console.error(`Post-translation fixes failed in ${relativePath}:`, error);
  process.exit(1);
});
