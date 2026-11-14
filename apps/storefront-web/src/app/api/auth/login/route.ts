import { NextRequest, NextResponse } from "next/server";
import { appConfig } from "@/lib/config";
import { oauthCookieName, secureCookieOptions } from "@/lib/cookies";
import { authorizationUrl, safeReturnTo } from "@/lib/oidc";
import { signOpaqueValue } from "@/lib/random";
import { oauthTransactionManager } from "@/lib/session";

export const runtime = "nodejs";

export async function GET(request: NextRequest) {
  const config = appConfig();
  const { id, transaction } = await oauthTransactionManager().create(
    safeReturnTo(request.nextUrl.searchParams.get("returnTo")),
  );
  const response = NextResponse.redirect(authorizationUrl(transaction, config));
  response.cookies.set(
    oauthCookieName(config.secureCookies),
    signOpaqueValue(id, config.sessionSecret),
    secureCookieOptions(config.secureCookies, 600),
  );
  return response;
}
