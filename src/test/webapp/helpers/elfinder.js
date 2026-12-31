/** Bootstrap moves the file caption's title while its tooltip is open. */
function fileSelector(name) {
    const title = JSON.stringify(name);
    return `.elfinder-cwd-filename:is([title=${title}], [data-bs-original-title=${title}])`;
}

module.exports = { fileSelector };
