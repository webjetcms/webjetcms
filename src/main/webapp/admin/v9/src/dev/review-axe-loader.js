// Give the bundled axe engine the preview's DOM without enabling scripts in the iframe.
// Shadow the UMD module hooks so each review gets a fresh engine and its own locale.
module.exports = source => `
    export default function createAxe(window) {
        const module = undefined, define = undefined;
        ${source}
        return window.axe;
    }
`;
