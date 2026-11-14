import { describe, expect, it } from "vitest";
import { NextRequest } from "next/server";
import { proxy } from "@/proxy";

describe("storefront CSP", () => {
  it("allows only the Braintree origins required by Hosted Fields", () => {
    const response = proxy(new NextRequest("http://localhost:3000/payment/braintree/reference"));
    const policy = response.headers.get("content-security-policy");

    expect(policy).toContain("frame-src 'self' https://assets.braintreegateway.com");
    expect(policy).toContain("connect-src 'self' https://*.braintree-api.com https://*.braintreegateway.com");
  });
});
