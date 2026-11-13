"use client";

import Script from "next/script";
import { useRouter } from "next/navigation";
import { FormEvent, useEffect, useRef, useState } from "react";

type CheckoutDetails = {
  clientToken: string;
  amount: number;
  currency: string;
  providerTransactionReference: string;
};

type HostedFieldsInstance = {
  tokenize(): Promise<{ nonce: string }>;
  teardown(): Promise<void>;
};

type BraintreeWindow = Window & {
  braintree?: {
    client: { create(input: { authorization: string }): Promise<unknown> };
    hostedFields: {
      create(input: {
        client: unknown;
        styles: Record<string, Record<string, string>>;
        fields: Record<string, { selector: string; placeholder: string }>;
      }): Promise<HostedFieldsInstance>;
    };
  };
};

export default function BraintreeCheckoutPage({ params }: { params: Promise<{ reference: string }> }) {
  const [reference, setReference] = useState("");
  const [details, setDetails] = useState<CheckoutDetails | null>(null);
  const [scriptsLoaded, setScriptsLoaded] = useState(0);
  const [message, setMessage] = useState("Đang chuẩn bị Braintree Sandbox…");
  const [submitting, setSubmitting] = useState(false);
  const [fieldsReady, setFieldsReady] = useState(false);
  const hostedFields = useRef<HostedFieldsInstance | null>(null);
  const initializing = useRef(false);
  const router = useRouter();

  useEffect(() => {
    void params.then(({ reference: value }) => setReference(value));
  }, [params]);

  useEffect(() => {
    if (!reference) return;
    void fetch(`/api/bff/api/v1/payments/braintree/${encodeURIComponent(reference)}/client-token`, {
      cache: "no-store",
    }).then(async (response) => {
      if (response.status === 401) {
        router.push(`/api/auth/login?returnTo=${encodeURIComponent(window.location.pathname)}`);
        return;
      }
      if (!response.ok) throw new Error("Không thể mở phiên thanh toán sandbox.");
      setDetails(await response.json() as CheckoutDetails);
    }).catch((error: unknown) => setMessage(error instanceof Error ? error.message : "Checkout không khả dụng."));
  }, [reference, router]);

  useEffect(() => {
    if (!details || scriptsLoaded < 2 || hostedFields.current || initializing.current) return;
    const sdk = (window as BraintreeWindow).braintree;
    if (!sdk) return;
    initializing.current = true;
    void sdk.client.create({ authorization: details.clientToken })
      .then((client) => sdk.hostedFields.create({
        client,
        styles: {
          input: { color: "#f6f7f9", "font-size": "16px" },
          ":focus": { color: "#83e6c3" },
          ".invalid": { color: "#ff8b8b" },
        },
        fields: {
          number: { selector: "#card-number", placeholder: "4111 1111 1111 1111" },
          expirationDate: { selector: "#expiration-date", placeholder: "MM/YY" },
          cvv: { selector: "#cvv", placeholder: "123" },
        },
      }))
      .then((instance) => {
        hostedFields.current = instance;
        setFieldsReady(true);
        setMessage("Sẵn sàng thanh toán bằng thẻ test của Braintree Sandbox.");
      })
      .catch(() => setMessage("Không thể khởi tạo vùng nhập thẻ an toàn."))
      .finally(() => { initializing.current = false; });
    return () => {
      const instance = hostedFields.current;
      hostedFields.current = null;
      setFieldsReady(false);
      if (instance) void instance.teardown();
    };
  }, [details, scriptsLoaded]);

  async function pay(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!hostedFields.current || !reference) return;
    setSubmitting(true);
    setMessage("Đang gửi giao dịch tới Braintree Sandbox…");
    try {
      const [{ nonce }, csrfResponse] = await Promise.all([
        hostedFields.current.tokenize(),
        fetch("/api/auth/csrf", { cache: "no-store" }),
      ]);
      if (!csrfResponse.ok) throw new Error("Phiên đăng nhập đã hết hạn.");
      const { csrfToken } = await csrfResponse.json() as { csrfToken: string };
      const response = await fetch(`/api/bff/api/v1/payments/braintree/${encodeURIComponent(reference)}/checkout`, {
        method: "POST",
        headers: { "content-type": "application/json", "x-csrf-token": csrfToken },
        body: JSON.stringify({ paymentMethodNonce: nonce }),
      });
      const body = await response.json() as { providerPaymentId?: string; detail?: string };
      if (!response.ok) throw new Error(body.detail ?? "Braintree Sandbox từ chối giao dịch.");
      setMessage(`Thanh toán sandbox thành công. Mã giao dịch: ${body.providerPaymentId ?? "đã ghi nhận"}`);
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "Thanh toán sandbox thất bại.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="checkout-shell">
      <Script src="https://js.braintreegateway.com/web/3.147.0/js/client.min.js"
        strategy="afterInteractive" onLoad={() => setScriptsLoaded((value) => value + 1)} />
      <Script src="https://js.braintreegateway.com/web/3.147.0/js/hosted-fields.min.js"
        strategy="afterInteractive" onLoad={() => setScriptsLoaded((value) => value + 1)} />
      <p className="eyebrow">Braintree Sandbox</p>
      <h1>Thanh toán thử nghiệm</h1>
      {details && <p className="checkout-total">Tổng tiền: {details.amount.toLocaleString("vi-VN")} {details.currency}</p>}
      <form className="payment-form" onSubmit={pay}>
        <label>Số thẻ<div id="card-number" className="hosted-field" /></label>
        <div className="payment-form-row">
          <label>Hết hạn<div id="expiration-date" className="hosted-field" /></label>
          <label>CVV<div id="cvv" className="hosted-field" /></label>
        </div>
        <button className="primary-action payment-submit" disabled={!fieldsReady || submitting}>
          {submitting ? "Đang xử lý…" : "Thanh toán sandbox"}
        </button>
      </form>
      <p className="checkout-message" role="status">{message}</p>
      <p className="sandbox-note">Dữ liệu thẻ đi thẳng vào iframe của Braintree; backend chỉ nhận payment nonce.</p>
    </section>
  );
}
