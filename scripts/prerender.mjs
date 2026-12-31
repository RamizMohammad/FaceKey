// Writes one static HTML file per page into dist/, from the client build's
// dist/index.html and the server build in dist-server/.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const dist = path.join(root, "dist");
const template = fs.readFileSync(path.join(dist, "index.html"), "utf8");
const server = await import(pathToFileURL(path.join(root, "dist-server", "entry-server.js")).href);

for (const route of server.routes) {
  const { html, head } = server.render(route.path);
  const page = template.replace("<!--head-->", head).replace("<!--app-->", html);
  const file = path.join(dist, route.path.replace(/^\//, ""), "index.html");
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, page);
  console.log("prerendered", route.path);
}

fs.rmSync(path.join(root, "dist-server"), { recursive: true, force: true });
