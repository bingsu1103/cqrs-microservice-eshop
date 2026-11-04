import { NextRequest, NextResponse } from "next/server";
import { issueCsrfToken } from "@/lib/csrf";
import { readSession } from "@/lib/request-session";
import { sessionManager } from "@/lib/session";

export const runtime = "nodejs";

export async function GET(request: NextRequest) {
  const session = await readSession(request);
  if (!session) return NextResponse.json({ error: "unauthenticated" }, { status: 401 });
  const csrfToken = issueCsrfToken(session);
  await sessionManager().update(session);
  return NextResponse.json({ csrfToken }, { headers: { "cache-control": "no-store" } });
}
