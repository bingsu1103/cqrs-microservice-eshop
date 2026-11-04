import { NextRequest, NextResponse } from "next/server";
import { readSession } from "@/lib/request-session";

export const runtime = "nodejs";

export async function GET(request: NextRequest) {
  const session = await readSession(request);
  return NextResponse.json(
    session ? { authenticated: true, user: session.user } : { authenticated: false, user: null },
    { headers: { "cache-control": "no-store" } },
  );
}
