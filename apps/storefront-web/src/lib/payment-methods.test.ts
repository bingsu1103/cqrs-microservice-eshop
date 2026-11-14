import { describe, expect, it } from "vitest";
import { checkoutPaymentMethods } from "@/lib/payment-methods";

describe("checkoutPaymentMethods", () => {
  it("only exposes the sandbox provider configured by the backend", () => {
    expect(checkoutPaymentMethods.map((method) => method.provider)).toEqual(["BRAINTREE"]);
  });
});
