import "server-only";
import { createRemoteJWKSet, jwtVerify, type JWTPayload } from "jose";
import { appConfig, type AppConfig } from "./config";
import { sha256 } from "./random";
import type { OAuthTransaction, ServerSession, SessionUser } from "./session";

type TokenResponse = {
  access_token: string;
  expires_in: number;
  refresh_expires_in: number;
  refresh_token: string;
  id_token?: string;
  token_type: string;
};

function endpoints(config: AppConfig) {
  const base = `${config.issuer}/protocol/openid-connect`;
  return {
    authorization: `${base}/auth`, token: `${base}/token`, logout: `${base}/logout`,
    jwks: `${base}/certs`,
  };
}

export function safeReturnTo(value: string | null): string {
  if (!value || !value.startsWith("/") || value.startsWith("//") || value.includes("\\")) return "/";
  return value;
}

export function authorizationUrl(transaction: OAuthTransaction, config = appConfig()): URL {
  const url = new URL(endpoints(config).authorization);
  url.search = new URLSearchParams({
    client_id: config.clientId,
    redirect_uri: `${config.appBaseUrl}/api/auth/callback`,
    response_type: "code",
    scope: "openid profile email",
    state: transaction.state,
    nonce: transaction.nonce,
    code_challenge: sha256(transaction.codeVerifier),
    code_challenge_method: "S256",
  }).toString();
  return url;
}

async function tokenRequest(params: URLSearchParams, config: AppConfig): Promise<TokenResponse> {
  const response = await fetch(endpoints(config).token, {
    method: "POST",
    headers: {
      "content-type": "application/x-www-form-urlencoded",
      authorization: `Basic ${Buffer.from(`${config.clientId}:${config.clientSecret}`).toString("base64")}`,
    },
    body: params,
    cache: "no-store",
    signal: AbortSignal.timeout(10_000),
  });
  if (!response.ok) throw new Error(`Keycloak token request failed with status ${response.status}`);
  return response.json() as Promise<TokenResponse>;
}

const jwksByIssuer = new Map<string, ReturnType<typeof createRemoteJWKSet>>();
async function verifyIdToken(idToken: string, nonce: string | undefined, config: AppConfig): Promise<JWTPayload> {
  let jwks = jwksByIssuer.get(config.issuer);
  if (!jwks) {
    jwks = createRemoteJWKSet(new URL(endpoints(config).jwks));
    jwksByIssuer.set(config.issuer, jwks);
  }
  const { payload } = await jwtVerify(idToken, jwks, {
    issuer: config.issuer,
    audience: config.clientId,
  });
  if (nonce !== undefined && payload.nonce !== nonce) throw new Error("OIDC nonce does not match");
  return payload;
}

function userFromClaims(payload: JWTPayload): SessionUser {
  const realmAccess = payload.realm_access as { roles?: unknown } | undefined;
  const roles = Array.isArray(realmAccess?.roles)
    ? realmAccess.roles.filter((role): role is string => typeof role === "string")
    : [];
  if (!payload.sub) throw new Error("ID token subject is missing");
  return {
    subject: payload.sub,
    username: typeof payload.preferred_username === "string" ? payload.preferred_username : undefined,
    email: typeof payload.email === "string" ? payload.email : undefined,
    name: typeof payload.name === "string" ? payload.name : undefined,
    roles,
  };
}

export async function exchangeCode(
  code: string,
  transaction: OAuthTransaction,
  config = appConfig(),
): Promise<Omit<ServerSession, "id" | "createdAt" | "lastSeenAt">> {
  const tokens = await tokenRequest(new URLSearchParams({
    grant_type: "authorization_code",
    code,
    redirect_uri: `${config.appBaseUrl}/api/auth/callback`,
    code_verifier: transaction.codeVerifier,
  }), config);
  if (!tokens.id_token) throw new Error("Keycloak did not return an ID token");
  const claims = await verifyIdToken(tokens.id_token, transaction.nonce, config);
  const now = Date.now();
  return {
    accessToken: tokens.access_token,
    refreshToken: tokens.refresh_token,
    idToken: tokens.id_token,
    accessTokenExpiresAt: now + tokens.expires_in * 1000,
    refreshTokenExpiresAt: now + tokens.refresh_expires_in * 1000,
    user: userFromClaims(claims),
  };
}

export async function refreshSession(session: ServerSession, config = appConfig()): Promise<ServerSession> {
  const tokens = await tokenRequest(new URLSearchParams({
    grant_type: "refresh_token", refresh_token: session.refreshToken,
  }), config);
  const now = Date.now();
  return {
    ...session,
    accessToken: tokens.access_token,
    refreshToken: tokens.refresh_token,
    idToken: tokens.id_token ?? session.idToken,
    accessTokenExpiresAt: now + tokens.expires_in * 1000,
    refreshTokenExpiresAt: now + tokens.refresh_expires_in * 1000,
  };
}

export async function revokeSession(session: ServerSession, config = appConfig()): Promise<void> {
  const response = await fetch(endpoints(config).logout, {
    method: "POST",
    headers: {
      "content-type": "application/x-www-form-urlencoded",
      authorization: `Basic ${Buffer.from(`${config.clientId}:${config.clientSecret}`).toString("base64")}`,
    },
    body: new URLSearchParams({ refresh_token: session.refreshToken }),
    cache: "no-store",
    signal: AbortSignal.timeout(10_000),
  });
  if (!response.ok) throw new Error(`Keycloak logout failed with status ${response.status}`);
}
