const fs = require("node:fs");
const glob = require("glob");
const path = require("node:path");
const pug = require("pug");

function createPugRenderLocals(data, files, outputFile, publicPath) {
    return {
        htmlWebpackPlugin: {
            options: {
                data,
                filename: outputFile
            },
            files
        },
        require: function(assetPath) {
            if (assetPath.includes("favicon")) return publicPath + "images/favicon-cms.ico";
            return publicPath + "images/" + path.basename(assetPath);
        }
    };
}

function compilePugToHtml(options) {
    const templatePath = path.resolve(options.baseDir, "views/pages" + options.page + ".pug");
    const outputFile = path.resolve(options.distDir, "views" + options.page + ".html");

    return pug.renderFile(templatePath, createPugRenderLocals(options.data, options.files, outputFile, options.data.publicPath));
}

function writeHtmlFile(outputFile, html) {
    fs.mkdirSync(path.dirname(outputFile), { recursive: true });
    fs.writeFileSync(outputFile, html);
}

// Only normal administration screens participate. Modal, iframe and component templates
// keep their document lifecycle. Application screens opt in explicitly.
function writeFragmentRoutes(options) {
    const routes = new Set(["/admin/v9/"]);
    const standalone = new Set(["/apps/default", "/users/self", "/files/file_prop", "/files/folder_prop",
        "/webpages/approve-group", "/webpages/approve-del-group"]);
    for (const page of options.pages) {
        const template = fs.readFileSync(path.join(options.baseDir, "views/pages", page + ".pug"), "utf8");
        if (standalone.has(page) || !template.startsWith("extends ../../partials/layout")) continue;
        routes.add("/admin/v9" + page + "/");
        if (page.endsWith("/index")) routes.add("/admin/v9" + page.slice(0, -5));
    }
    const apps = JSON.parse(fs.readFileSync(path.join(options.baseDir, "views/fragment-apps.json"), "utf8"));
    for (const [app, pages] of Object.entries(apps)) {
        const base = "/apps/" + app + "/admin/";
        for (const page of pages) {
            if (!fs.existsSync(path.join(options.baseDir, "../..", base, page + ".html"))) {
                throw new Error("Missing fragment screen " + base + page + ".html");
            }
            routes.add(base + page + "/");
            if (page === "index") {
                routes.add(base);
                routes.add(base + "index.html");
            }
        }
    }
    writeHtmlFile(path.join(options.distDir, "fragment-routes.txt"), [...routes].sort().join("\n"));
}

function compileAllPugPages(options) {
    const startTime = Date.now();

    writeFragmentRoutes(options);
    options.pages.forEach(page => {
        const html = compilePugToHtml({
            baseDir: options.baseDir,
            data: options.data,
            distDir: options.distDir,
            files: options.files,
            page
        });
        writeHtmlFile(path.resolve(options.distDir, "views" + page + ".html"), html);
    });

    // Render standalone Thymeleaf fragments without a page layout.
    const includesDir = path.resolve(options.baseDir, "views/includes");
    glob.sync("**/*.pug", { cwd: includesDir }).forEach(file => {
        const outputFile = path.resolve(options.distDir, "views/includes", file.replace(/\.pug$/, ".html"));
        const html = pug.renderFile(path.join(includesDir, file),
            createPugRenderLocals(options.data, options.files, outputFile, options.data.publicPath));
        writeHtmlFile(outputFile, html);
    });

    return Date.now() - startTime;
}

function compileSinglePugPage(options) {
    const html = compilePugToHtml(options);
    writeHtmlFile(path.resolve(options.distDir, "views" + options.page + ".html"), html);
}

function getAllPugFiles(baseDir) {
    return glob.sync("**/*.pug", {
        cwd: path.resolve(baseDir, "views"),
        absolute: true
    });
}

function createPugFileToPageMap(baseDir, pages) {
    const pugFileToPage = new Map();

    pages.forEach(page => {
        const pugPath = path.resolve(baseDir, "views/pages" + page + ".pug");
        pugFileToPage.set(pugPath, page);
    });

    return pugFileToPage;
}

function getAssetFiles(compilation, publicPath, entryOrder) {
    const files = {
        css: [],
        js: []
    };
    const seen = new Set();

    function addAsset(file) {
        if (seen.has(file) || file.endsWith(".map")) return;

        if (file.endsWith(".css")) {
            files.css.push(publicPath + file);
            seen.add(file);
            return;
        }

        if (file.endsWith(".js")) {
            files.js.push(publicPath + file);
            seen.add(file);
        }
    }

    entryOrder.forEach(name => {
        const entrypoint = compilation.entrypoints.get(name);
        if (!entrypoint) return;

        entrypoint.getFiles().forEach(addAsset);
    });

    compilation.entrypoints.forEach((entrypoint, name) => {
        if (entryOrder.includes(name)) return;
        entrypoint.getFiles().forEach(addAsset);
    });

    return files;
}

module.exports = {
    compileAllPugPages,
    compileSinglePugPage,
    createPugFileToPageMap,
    getAllPugFiles,
    getAssetFiles
};
