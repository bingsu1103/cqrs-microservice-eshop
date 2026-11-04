import { describe, expect, it } from "vitest";
import { OAuthTransactionManager, SessionManager, type ExpiringStore } from "./session";

class MemoryStore implements ExpiringStore {
  values = new Map<string, string>();
  ttl = new Map<string, number>();
  async get(key: string) { return this.values.get(key) ?? null; }
  async set(key: string, value: string, ttlSeconds: number) {
    this.values.set(key, value);
    this.ttl.set(key, ttlSeconds);
  }
  async delete(key: string) { this.values.delete(key); }
}

const input = {
  accessToken: "access", refreshToken: "refresh", idToken: "id",
  accessTokenExpiresAt: 10_000, refreshTokenExpiresAt: 20_000,
  user: { subject: "user-1", roles: ["customer"] },
};

describe("SessionManager", () => {
  it("stores only a random identifier as lookup key and returns the session", async () => {
    const store = new MemoryStore();
    const manager = new SessionManager(store, { sessionIdleSeconds: 30, sessionAbsoluteSeconds: 60 }, () => 1000);
    const created = await manager.create(input);
    expect(store.values.has(`session:${created.id}`)).toBe(true);
    expect((await manager.get(created.id))?.user.subject).toBe("user-1");
    expect(store.ttl.get(`session:${created.id}`)).toBe(30);
    created.csrfHash = "hash";
    await manager.update(created);
    await manager.delete(created.id);
    expect(await manager.get(created.id)).toBeNull();
  });

  it("expires idle sessions", async () => {
    let now = 1000;
    const store = new MemoryStore();
    const manager = new SessionManager(store, { sessionIdleSeconds: 1, sessionAbsoluteSeconds: 60 }, () => now);
    const created = await manager.create(input);
    now = 2101;
    expect(await manager.get(created.id)).toBeNull();
    expect(store.values.size).toBe(0);
  });

  it("expires sessions at the absolute deadline", async () => {
    let now = 1000;
    const store = new MemoryStore();
    const manager = new SessionManager(store, { sessionIdleSeconds: 100, sessionAbsoluteSeconds: 1 }, () => now);
    const created = await manager.create(input);
    now = 2101;
    expect(await manager.get(created.id)).toBeNull();
  });
});

describe("OAuthTransactionManager", () => {
  it("consumes a transaction only once", async () => {
    const store = new MemoryStore();
    const manager = new OAuthTransactionManager(store, () => 1000);
    const created = await manager.create("/admin");
    expect((await manager.consume(created.id))?.returnTo).toBe("/admin");
    expect(await manager.consume(created.id)).toBeNull();
  });
});
