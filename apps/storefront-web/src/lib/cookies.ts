export const SESSION_COOKIE_DEV = "eshop-session";
export const SESSION_COOKIE_PROD = "__Host-eshop-session";
export const OAUTH_COOKIE_DEV = "eshop-oauth";
export const OAUTH_COOKIE_PROD = "__Host-eshop-oauth";

export function sessionCookieName(production: boolean): string {
  return production ? SESSION_COOKIE_PROD : SESSION_COOKIE_DEV;
}

export function oauthCookieName(production: boolean): string {
  return production ? OAUTH_COOKIE_PROD : OAUTH_COOKIE_DEV;
}

export function secureCookieOptions(production: boolean, maxAge: number) {
  return {
    httpOnly: true,
    secure: production,
    sameSite: "lax" as const,
    path: "/",
    maxAge,
    priority: "high" as const,
  };
}
