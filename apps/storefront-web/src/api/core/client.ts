import { z } from "zod";
import { ApiError, problemDetailsSchema } from "@/api/core/problem";

const SAFE_METHODS = new Set(["GET", "HEAD", "OPTIONS"]);
const DEFAULT_TIMEOUT_MS = 10_000;

type SearchValue = string | number | boolean | null | undefined;

export type ApiRequest<T> = {
  path: string;
  schema: z.ZodType<T>;
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  search?: Record<string, SearchValue>;
  body?: unknown;
  headers?: HeadersInit;
  timeoutMs?: number;
  signal?: AbortSignal;
  idempotencyKey?: string;
};

function buildUrl(path: string, search?: Record<string, SearchValue>): string {
  const normalized = path.replace(/^\/+/, "");
  const url = new URL(`/api/bff/${normalized}`, window.location.origin);
  for (const [key, value] of Object.entries(search ?? {})) {
    if (value !== undefined && value !== null && value !== "") url.searchParams.set(key, String(value));
  }
  return `${url.pathname}${url.search}`;
}

async function csrfToken(): Promise<string> {
  const response = await fetch("/api/auth/csrf", { cache: "no-store", credentials: "same-origin" });
  if (!response.ok) throw new ApiError("Phiên đăng nhập đã hết hạn.", response.status);
  return z.object({ csrfToken: z.string().min(1) }).parse(await response.json()).csrfToken;
}

async function readError(response: Response): Promise<ApiError> {
  const correlationId = response.headers.get("x-correlation-id") ?? undefined;
  const raw: unknown = await response.json().catch(() => undefined);
  const parsed = problemDetailsSchema.safeParse(raw);
  const problem = parsed.success ? parsed.data : undefined;
  const message = problem?.detail ?? problem?.title ?? (problem?.error === "unauthenticated" ? "Bạn cần đăng nhập để tiếp tục." : "Không thể hoàn tất yêu cầu. Vui lòng thử lại.");
  return new ApiError(message, response.status, problem, correlationId);
}

export async function apiRequest<T>(request: ApiRequest<T>): Promise<T> {
  const method = request.method ?? "GET";
  const headers = new Headers(request.headers);
  headers.set("accept", "application/json");
  if (request.body !== undefined) headers.set("content-type", "application/json");
  if (!SAFE_METHODS.has(method)) {
    headers.set("x-csrf-token", await csrfToken());
    headers.set("idempotency-key", request.idempotencyKey ?? crypto.randomUUID());
  }

  const timeout = AbortSignal.timeout(request.timeoutMs ?? DEFAULT_TIMEOUT_MS);
  const signal = request.signal ? AbortSignal.any([request.signal, timeout]) : timeout;
  let response: Response;
  try {
    response = await fetch(buildUrl(request.path, request.search), {
      method,
      headers,
      body: request.body === undefined ? undefined : JSON.stringify(request.body),
      cache: "no-store",
      credentials: "same-origin",
      signal,
    });
  } catch (error) {
    if (error instanceof DOMException && error.name === "TimeoutError") {
      throw new ApiError("Dịch vụ phản hồi quá lâu. Vui lòng thử lại.", 504);
    }
    throw new ApiError("Không thể kết nối đến dịch vụ. Vui lòng thử lại.", 503);
  }

  if (!response.ok) throw await readError(response);
  if (response.status === 204) return request.schema.parse(undefined);
  return request.schema.parse(await response.json());
}
