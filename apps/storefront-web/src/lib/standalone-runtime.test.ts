import { describe, expect, it } from "vitest";
import packageJson from "../../package.json";

describe("standalone runtime scripts", () => {
  it("packages static assets and starts the generated standalone server", () => {
    expect(packageJson.scripts.build).toContain("scripts/prepare-standalone.mjs");
    expect(packageJson.scripts.start).toBe("node --env-file-if-exists=.env.local .next/standalone/apps/storefront-web/server.js");
  });
});
