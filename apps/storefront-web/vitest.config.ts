import { defineConfig } from "vitest/config";
import path from "node:path";

export default defineConfig({
  resolve: { alias: {
    "@": path.resolve(import.meta.dirname, "src"),
    "server-only": path.resolve(import.meta.dirname, "test/server-only.ts"),
  } },
  test: {
    environment: "node",
    include: ["src/**/*.test.ts"],
    coverage: {
      provider: "v8",
      reporter: ["text", "html", "json-summary", "lcov"],
      include: ["src/lib/**/*.ts"],
      exclude: ["src/lib/redis.ts"],
      thresholds: { lines: 80, branches: 70, functions: 80, statements: 80 },
    },
  },
});
