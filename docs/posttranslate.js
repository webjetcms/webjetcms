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

// Deepmark translates link fragments independently of the destination headings.
const englishStorageLinks = [
  { from: /#(?:move-index-on-update|migrate-index-on-update)\)/g, to: '#index-movement-during-update)' },
  { from: /#move-history-on-(?:update|upgrade)\)/g, to: '#moving-history-when-updating)' },
  { from: /#move-on-update\)/g, to: '#move-when-updating)' },
  { from: /#pod-(?:exchange|swapping)-in-kubernetes\)/g, to: '#replacing-pods-in-kubernetes)' },
  { from: /#(?:export-and-restore-(?:repository|storage)|úlo[žj]isko-exportov-(?:a-)?obnovy)\)/gi, to: '#export-and-recovery-repository)' },
  { from: /#(?:karta-export-+import|export---import[ -]tab|export-import tab)\)/gi, to: '#export-import-tab)' },
  { from: /#secure-storage-settings\)/g, to: '#secure-storage-setup)' },
  { from: /#(?:[Ll]ucene-index-storage|Lucene-index-repository)\)/g, to: '#lucene-index-repository)' },
  { from: /#create-(?:a-web-page|website)-index\)/g, to: '#creating-a-website-index)' },
  { from: /#exact-node-list\)/g, to: '#exact-list-of-nodes)' },
  { from: /#mode-auto\)/g, to: '#auto-mode)' },
  { from: /#multiple-domain-management\)/g, to: '#managing-multiple-domains)' },
];

const czechStorageLinks = [
  { from: /#karta-export---import\)/g, to: '#karta-export-import)' },
  // Docsify preserves uppercase Ú in heading IDs.
  { from: /#úložiště-(indexu-lucene|exportů-a-obnovy)\)/g, to: '#Úložiště-$1)' },
  { from: /#úložisko-exportov-a-obnovy\)/gi, to: '#Úložiště-exportů-a-obnovy)' },
  { from: /#presun-(indexu|historie)-při-aktualizaci\)/g, to: '#přesun-$1-při-aktualizaci)' },
  { from: /#výměna-pod-v-kubernetes\)/g, to: '#výměna-podů-v-kubernetes)' },
  { from: /#(?:webová-aplikace-pouze pro čtení|web-aplikace-pouze-ke-čtení)\)/g, to: '#webová-aplikace-pouze-ke-čtení)' },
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
    comment: 'syncExportStorageDir table values',
    files: ['en/redactor/webpages/import-export.md'],
    from: /^\| `car` \|/gm,
    to: '| `auto` |',
  },
  {
    comment: 'Cluster auto mode heading',
    files: ['en/install/config/README.md'],
    from: /^### Car mode$/gm,
    to: '### Auto mode',
  },
  {
    comment: 'File rollback migration instructions',
    files: ['en/redactor/files/fbrowser/README.md'],
    from: 'transfer each folder with the date and its file with the same name `rollbackArchivePath` from the original `.json`',
    to: 'move each dated folder and its matching `.json` file from `rollbackArchivePath`',
  },
  {
    comment: 'English external storage section links',
    files: [
      'en/CHANGELOG-2026.md', 'en/ROADMAP.md', 'en/install/architecture.md',
      'en/install/config/README.md', 'en/sysadmin/pentests/README.md', 'en/redactor/apps/search/README.md',
      'en/admin/setup/configuration/README.md', 'en/redactor/files/fbrowser/README.md', 'en/redactor/webpages/import-export.md',
    ],
    from: englishStorageLinks.map(fix => fix.from),
    to: englishStorageLinks.map(fix => fix.to),
  },
  {
    comment: 'Czech file history example domain',
    files: ['cs/redactor/files/fbrowser/README.md'],
    from: /example\.cz\/WEB-INF\/libfilehistory\//g,
    to: 'example.sk/WEB-INF/libfilehistory/',
  },
  {
    comment: 'Czech language code for the Lucene indexing job',
    files: ['cs/redactor/apps/search/README.md'],
    from: /`sk\|en` pro češtinu/g,
    to: '`cz|en` pro češtinu',
  },
  {
    comment: 'Czech external storage section links',
    files: [
      'cs/CHANGELOG-2026.md', 'cs/ROADMAP.md', 'cs/install/architecture.md', 'cs/install/config/README.md',
      'cs/sysadmin/pentests/README.md', 'cs/admin/setup/configuration/README.md',
      'cs/redactor/files/fbrowser/README.md', 'cs/redactor/webpages/import-export.md',
    ],
    from: czechStorageLinks.map(fix => fix.from),
    to: czechStorageLinks.map(fix => fix.to),
  },
  {
    comment: 'Czech domain management link',
    files: ['cs/sysadmin/pentests/README.md'],
    from: '#zpráva-více-domén)',
    to: '#správa-více-domén)',
  },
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
