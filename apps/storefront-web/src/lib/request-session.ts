import "server-only";
import type { NextRequest, NextResponse } from "next/server";
import { appConfig } from "./config";
import { sessionCookieName, secureCookieOptions } from "./cookies";
import { refreshSession } from "./oidc";
import { signOpaqueValue, verifyOpaqueValue } from "./random";
import { sessionManager, type ServerSession } from "./session";

export async function readSession(request: NextRequest): Promise<ServerSession | null> {
  const config = appConfig();
  const cookie = request.cookies.get(sessionCookieName(config.secureCookies))?.value;
  const id = cookie ? verifyOpaqueValue(cookie, config.sessionSecret) : null;
  if (!id) return null;
  try {
    return await sessionManager().get(id);
  } catch {
    return null;
  }
}

export async function requireFreshSession(request: NextRequest): Promise<ServerSession | null> {
  const session = await readSession(request);
  if (!session) return null;
  if (session.refreshTokenExpiresAt <= Date.now()) {
    await sessionManager().delete(session.id);
    return null;
  }
  if (session.accessTokenExpiresAt - Date.now() <= 30_000) {
    try {
      const refreshed = await refreshSession(session);
      await sessionManager().update(refreshed);
      return refreshed;
    } catch {
      await sessionManager().delete(session.id);
      return null;
    }
  }
  return session;
}

export function setSessionCookie(response: NextResponse, id: string): void {
  const config = appConfig();
  response.cookies.set(sessionCookieName(config.secureCookies), signOpaqueValue(id, config.sessionSecret), secureCookieOptions(
    config.secureCookies, config.sessionAbsoluteSeconds,
  ));
}

export function clearSessionCookie(response: NextResponse): void {
  const config = appConfig();
  response.cookies.set(sessionCookieName(config.secureCookies), "", {
    ...secureCookieOptions(config.secureCookies, 0), maxAge: 0,
  });
}
