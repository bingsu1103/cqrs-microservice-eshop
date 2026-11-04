import "server-only";
import { appConfig, type AppConfig } from "./config";
import { redis } from "./redis";
import { randomUrlSafe } from "./random";

export type SessionUser = {
  subject: string;
  username?: string;
  email?: string;
  name?: string;
  roles: string[];
};

export type ServerSession = {
  id: string;
  accessToken: string;
  refreshToken: string;
  idToken: string;
  accessTokenExpiresAt: number;
  refreshTokenExpiresAt: number;
  createdAt: number;
  lastSeenAt: number;
  csrfHash?: string;
  user: SessionUser;
};

export type OAuthTransaction = {
  state: string;
  nonce: string;
  codeVerifier: string;
  returnTo: string;
  createdAt: number;
};

export interface ExpiringStore {
  get(key: string): Promise<string | null>;
  set(key: string, value: string, ttlSeconds: number): Promise<void>;
  delete(key: string): Promise<void>;
}

export class RedisExpiringStore implements ExpiringStore {
  async get(key: string) { return (await redis()).get(key); }
  async set(key: string, value: string, ttlSeconds: number) {
    await (await redis()).set(key, value, { EX: ttlSeconds });
  }
  async delete(key: string) { await (await redis()).del(key); }
}

export class SessionManager {
  constructor(
    private readonly store: ExpiringStore,
    private readonly config: Pick<AppConfig, "sessionIdleSeconds" | "sessionAbsoluteSeconds">,
    private readonly now: () => number = Date.now,
  ) {}

  async create(input: Omit<ServerSession, "id" | "createdAt" | "lastSeenAt">): Promise<ServerSession> {
    const now = this.now();
    const session = { ...input, id: randomUrlSafe(), createdAt: now, lastSeenAt: now };
    await this.persist(session);
    return session;
  }

  async get(id: string, touch = true): Promise<ServerSession | null> {
    const raw = await this.store.get(`session:${id}`);
    if (!raw) return null;
    const session = JSON.parse(raw) as ServerSession;
    const now = this.now();
    if (now - session.lastSeenAt > this.config.sessionIdleSeconds * 1000
        || now - session.createdAt > this.config.sessionAbsoluteSeconds * 1000) {
      await this.delete(id);
      return null;
    }
    if (touch) {
      session.lastSeenAt = now;
      await this.persist(session);
    }
    return session;
  }

  async update(session: ServerSession): Promise<void> { await this.persist(session); }
  async delete(id: string): Promise<void> { await this.store.delete(`session:${id}`); }

  private async persist(session: ServerSession): Promise<void> {
    const absoluteRemaining = Math.ceil(
      (session.createdAt + this.config.sessionAbsoluteSeconds * 1000 - this.now()) / 1000,
    );
    const ttl = Math.max(1, Math.min(this.config.sessionIdleSeconds, absoluteRemaining));
    await this.store.set(`session:${session.id}`, JSON.stringify(session), ttl);
  }
}

export class OAuthTransactionManager {
  constructor(private readonly store: ExpiringStore, private readonly now: () => number = Date.now) {}

  async create(returnTo: string): Promise<{ id: string; transaction: OAuthTransaction }> {
    const id = randomUrlSafe();
    const transaction = {
      state: randomUrlSafe(), nonce: randomUrlSafe(), codeVerifier: randomUrlSafe(64),
      returnTo, createdAt: this.now(),
    };
    await this.store.set(`oauth:${id}`, JSON.stringify(transaction), 600);
    return { id, transaction };
  }

  async consume(id: string): Promise<OAuthTransaction | null> {
    const key = `oauth:${id}`;
    const value = await this.store.get(key);
    await this.store.delete(key);
    return value ? JSON.parse(value) as OAuthTransaction : null;
  }
}

const store = new RedisExpiringStore();
let sessions: SessionManager | undefined;
let oauthTransactions: OAuthTransactionManager | undefined;

export function sessionManager(): SessionManager {
  sessions ??= new SessionManager(store, appConfig());
  return sessions;
}

export function oauthTransactionManager(): OAuthTransactionManager {
  oauthTransactions ??= new OAuthTransactionManager(store);
  return oauthTransactions;
}
