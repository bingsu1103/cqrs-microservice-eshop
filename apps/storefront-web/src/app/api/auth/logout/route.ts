import { NextRequest, NextResponse } from "next/server";
import { isTrustedMutationRequest, verifyCsrfToken } from "@/lib/csrf";
import { revokeSession } from "@/lib/oidc";
import { clearSessionCookie, readSession } from "@/lib/request-session";
import { sessionManager } from "@/lib/session";

export const runtime = "nodejs";

export async function POST(request: NextRequest) {
  const session = await readSession(request);
  if (!session) {
    const response = new NextResponse(null, { status: 204 });
    clearSessionCookie(response);
    return response;
  }
  if (!isTrustedMutationRequest(request) || !verifyCsrfToken(session, request.headers.get("x-csrf-token"))) {
    return NextResponse.json({ error: "csrf_validation_failed" }, { status: 403 });
  }
  try { await revokeSession(session); } catch { /* Local logout remains authoritative for this browser. */ }
  await sessionManager().delete(session.id);
  const response = new NextResponse(null, { status: 204 });
  clearSessionCookie(response);
  return response;
}
