import "server-only";
import { appConfig } from "./config";
import { randomUrlSafe, safeEqual, sha256 } from "./random";
import type { ServerSession } from "./session";

export function issueCsrfToken(session: ServerSession): string {
  const token = randomUrlSafe();
  session.csrfHash = sha256(token);
  return token;
}

export function verifyCsrfToken(session: ServerSession, token: string | null): boolean {
  return Boolean(session.csrfHash && token && safeEqual(session.csrfHash, sha256(token)));
}

export function isTrustedMutationRequest(request: Request, expectedOrigin = appConfig().appBaseUrl): boolean {
  const origin = request.headers.get("origin");
  if (!origin || origin !== new URL(expectedOrigin).origin) return false;
  const fetchSite = request.headers.get("sec-fetch-site");
  return fetchSite === null || fetchSite === "same-origin" || fetchSite === "same-site";
}
