import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import { braintreeCheckoutDetailsSchema, braintreeCheckoutResultSchema } from "@/api/payment/schemas";

describe("Braintree API boundary", () => {
  it("validates checkout details and results at runtime", () => {
    expect(braintreeCheckoutDetailsSchema.parse({ clientToken: "token", amount: 1000, currency: "VND", providerTransactionReference: "bt_ref" }).amount).toBe(1000);
    expect(braintreeCheckoutResultSchema.parse({ status: "SUCCEEDED", providerPaymentId: "sale-1" }).providerPaymentId).toBe("sale-1");
    expect(() => braintreeCheckoutDetailsSchema.parse({ clientToken: "", amount: -1, currency: "VND", providerTransactionReference: "" })).toThrow();
  });

  it("uses the shared API client instead of raw fetch in the payment page", () => {
    const page = readFileSync(resolve(process.cwd(), "src/app/payment/braintree/[reference]/page.tsx"), "utf8");
    expect(page).not.toContain("fetch(");
    expect(page).toContain("paymentApi.braintree");
  });
});
