const moment = require('moment');

// Use the same local clock as login/check and distinguish repeated times when DST ends.
module.exports = function e2eLogPrefix() {
    return `[E2E] ${moment().format('YYYY-MM-DD HH:mm:ss.SSS Z')}`;
};
