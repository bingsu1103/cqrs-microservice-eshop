import { NextRequest, NextResponse } from "next/server";
import { appConfig } from "@/lib/config";
import { isTrustedMutationRequest, verifyCsrfToken } from "@/lib/csrf";
import { clearSessionCookie, requireFreshSession } from "@/lib/request-session";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

const SAFE_METHODS = new Set(["GET", "HEAD", "OPTIONS"]);
const FORWARDED_REQUEST_HEADERS = ["accept", "content-type", "idempotency-key", "if-none-match"];
const FORWARDED_RESPONSE_HEADERS = [
  "cache-control", "content-type", "etag", "location", "retry-after",
  "x-correlation-id", "x-ratelimit-remaining",
];

type Context = { params: Promise<{ path: string[] }> };

function invalidPath(parts: string[]): boolean {
  return parts.length === 0 || parts.some((part) => !part || part === "." || part === ".." || part.includes("\\"));
}

async function handler(request: NextRequest, context: Context) {
  const { path } = await context.params;
  if (invalidPath(path)) return NextResponse.json({ error: "invalid_bff_path" }, { status: 400 });
  const safeMethod = SAFE_METHODS.has(request.method);
  const session = await requireFreshSession(request);
  if (!safeMethod && !session) return NextResponse.json({ error: "unauthenticated" }, { status: 401 });
  if (!safeMethod && (!isTrustedMutationRequest(request)
      || !verifyCsrfToken(session!, request.headers.get("x-csrf-token")))) {
    return NextResponse.json({ error: "csrf_validation_failed" }, { status: 403 });
  }

  const contentLength = Number(request.headers.get("content-length") ?? "0");
  if (contentLength > 1_048_576) return NextResponse.json({ error: "request_too_large" }, { status: 413 });

  const upstreamUrl = new URL(path.map(encodeURIComponent).join("/"), `${appConfig().gatewayUrl}/`);
  upstreamUrl.search = request.nextUrl.search;
  const headers = new Headers();
  for (const name of FORWARDED_REQUEST_HEADERS) {
    const value = request.headers.get(name);
    if (value) headers.set(name, value);
  }
  if (session) headers.set("authorization", `Bearer ${session.accessToken}`);
  headers.set("x-correlation-id", crypto.randomUUID());

  try {
    const upstream = await fetch(upstreamUrl, {
      method: request.method,
      headers,
      body: safeMethod ? undefined : await request.arrayBuffer(),
      cache: "no-store",
      redirect: "manual",
      signal: AbortSignal.timeout(10_000),
    });
    const responseHeaders = new Headers();
    for (const name of FORWARDED_RESPONSE_HEADERS) {
      const value = upstream.headers.get(name);
      if (value) responseHeaders.set(name, value);
    }
    return new NextResponse(upstream.body, { status: upstream.status, headers: responseHeaders });
  } catch {
    const response = NextResponse.json({ error: "upstream_unavailable" }, { status: 503 });
    if (!session && request.cookies.size > 0) clearSessionCookie(response);
    return response;
  }
}

export const GET = handler;
export const HEAD = handler;
export const POST = handler;
export const PUT = handler;
export const PATCH = handler;
export const DELETE = handler;
