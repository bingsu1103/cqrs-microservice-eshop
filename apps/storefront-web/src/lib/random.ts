import { createHash, createHmac, randomBytes, timingSafeEqual } from "node:crypto";

export function randomUrlSafe(bytes = 32): string {
  return randomBytes(bytes).toString("base64url");
}

export function sha256(value: string): string {
  return createHash("sha256").update(value, "utf8").digest("base64url");
}

export function safeEqual(left: string, right: string): boolean {
  const a = Buffer.from(left);
  const b = Buffer.from(right);
  return a.length === b.length && timingSafeEqual(a, b);
}

export function signOpaqueValue(value: string, secret: string): string {
  const signature = createHmac("sha256", secret).update(value, "utf8").digest("base64url");
  return `${value}.${signature}`;
}

export function verifyOpaqueValue(signedValue: string, secret: string): string | null {
  const separator = signedValue.lastIndexOf(".");
  if (separator <= 0 || separator === signedValue.length - 1) return null;
  const value = signedValue.slice(0, separator);
  return safeEqual(signOpaqueValue(value, secret), signedValue) ? value : null;
}
