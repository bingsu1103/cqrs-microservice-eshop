import { cpSync, existsSync, mkdirSync } from "node:fs";
import { resolve } from "node:path";

const appRoot = process.cwd();
const standaloneRoot = resolve(appRoot, ".next/standalone/apps/storefront-web");

if (!existsSync(resolve(standaloneRoot, "server.js"))) {
  throw new Error("Next.js standalone server was not generated");
}

const copies = [
  [resolve(appRoot, ".next/static"), resolve(standaloneRoot, ".next/static")],
  [resolve(appRoot, "public"), resolve(standaloneRoot, "public")],
];

for (const [source, destination] of copies) {
  if (!existsSync(source)) continue;
  mkdirSync(destination, { recursive: true });
  cpSync(source, destination, { recursive: true, force: true });
}

console.log("Standalone runtime assets prepared.");
