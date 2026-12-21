const fs = require('node:fs');
const path = require('node:path');

/** Load selected admin modules as one script for a test's VM or jsdom window. */
module.exports = function readAdminSource(...files) {
    return files.map(file => fs.readFileSync(path.resolve(__dirname, '../../../main/webapp/admin/v9', file), 'utf8')
        .replace(/^import .*;\r?\n/gm, '').replace(/^export /gm, '')).join('\n');
};
