import { NextRequest, NextResponse } from "next/server";
import { requireFreshSession } from "@/lib/request-session";

export const runtime = "nodejs";

export async function GET(request: NextRequest) {
  const session = await requireFreshSession(request);
  return NextResponse.json(
    session ? { authenticated: true, user: session.user } : { authenticated: false, user: null },
    { headers: { "cache-control": "no-store" } },
  );
}
