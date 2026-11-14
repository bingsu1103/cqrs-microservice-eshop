import { NextRequest, NextResponse } from "next/server";
import { appConfig } from "@/lib/config";
import { oauthCookieName, secureCookieOptions } from "@/lib/cookies";
import { exchangeCode } from "@/lib/oidc";
import { safeEqual, verifyOpaqueValue } from "@/lib/random";
import { clearSessionCookie, setSessionCookie } from "@/lib/request-session";
import { oauthTransactionManager, sessionManager } from "@/lib/session";

export const runtime = "nodejs";

function authError(request: NextRequest, code: string) {
  const config = appConfig();
  const response = NextResponse.redirect(new URL(`/auth/error?code=${encodeURIComponent(code)}`, request.url));
  clearSessionCookie(response);
  response.cookies.set(oauthCookieName(config.secureCookies), "", {
    ...secureCookieOptions(config.secureCookies, 0), maxAge: 0,
  });
  return response;
}

export async function GET(request: NextRequest) {
  const config = appConfig();
  const transactionCookie = request.cookies.get(oauthCookieName(config.secureCookies))?.value;
  const transactionId = transactionCookie
    ? verifyOpaqueValue(transactionCookie, config.sessionSecret)
    : null;
  const code = request.nextUrl.searchParams.get("code");
  const state = request.nextUrl.searchParams.get("state");
  if (!transactionId || !code || !state || request.nextUrl.searchParams.has("error")) {
    return authError(request, "invalid_callback");
  }
  const transaction = await oauthTransactionManager().consume(transactionId);
  if (!transaction || !safeEqual(transaction.state, state)) return authError(request, "state_mismatch");
  try {
    const session = await sessionManager().create(await exchangeCode(code, transaction, config));
    const response = NextResponse.redirect(new URL(transaction.returnTo, config.appBaseUrl));
    response.cookies.set(oauthCookieName(config.secureCookies), "", {
      ...secureCookieOptions(config.secureCookies, 0), maxAge: 0,
    });
    setSessionCookie(response, session.id);
    return response;
  } catch {
    return authError(request, "token_exchange_failed");
  }
}
