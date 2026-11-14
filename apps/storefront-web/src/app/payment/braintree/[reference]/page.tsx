"use client";

import Script from "next/script";
import { useRouter } from "next/navigation";
import { useMutation, useQuery } from "@tanstack/react-query";
import { FormEvent, useEffect, useRef, useState } from "react";
import { paymentApi, paymentKeys } from "@/api/payment/mutations";
import { ApiError } from "@/api/core/problem";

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
  const [scriptsLoaded, setScriptsLoaded] = useState(0);
  const [message, setMessage] = useState("Đang chuẩn bị Braintree Sandbox…");
  const [tokenizing, setTokenizing] = useState(false);
  const [fieldsReady, setFieldsReady] = useState(false);
  const hostedFields = useRef<HostedFieldsInstance | null>(null);
  const initializing = useRef(false);
  const checkoutAttempt = useRef<string | null>(null);
  const router = useRouter();
  const details = useQuery({
    queryKey: paymentKeys.braintree(reference),
    queryFn: () => paymentApi.braintreeDetails(reference),
    enabled: Boolean(reference),
    retry: false,
  });
  const checkout = useMutation({
    mutationFn: (nonce: string) => {
      checkoutAttempt.current ??= crypto.randomUUID();
      return paymentApi.braintreeCheckout(reference, nonce, checkoutAttempt.current);
    },
    onSuccess: (result) => setMessage(`Thanh toán sandbox thành công. Mã giao dịch: ${result.providerPaymentId}`),
    onError: (error) => setMessage(error.message || "Braintree Sandbox từ chối giao dịch."),
  });

  useEffect(() => {
    void params.then(({ reference: value }) => setReference(value));
  }, [params]);

  useEffect(() => {
    if (details.error instanceof ApiError && details.error.status === 401) {
      router.push(`/api/auth/login?returnTo=${encodeURIComponent(window.location.pathname)}`);
    }
  }, [details.error, router]);

  useEffect(() => {
    if (!details.data || scriptsLoaded < 2 || hostedFields.current || initializing.current) return;
    const sdk = (window as BraintreeWindow).braintree;
    if (!sdk) return;
    initializing.current = true;
    void sdk.client.create({ authorization: details.data.clientToken })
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
  }, [details.data, scriptsLoaded]);

  async function pay(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!hostedFields.current || !reference || checkout.isPending) return;
    setTokenizing(true);
    setMessage("Đang gửi giao dịch tới Braintree Sandbox…");
    try {
      const { nonce } = await hostedFields.current.tokenize();
      checkout.mutate(nonce);
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "Không thể đọc dữ liệu thẻ thử nghiệm.");
    } finally {
      setTokenizing(false);
    }
  }

  const submitting = tokenizing || checkout.isPending;
  const visibleMessage = details.error && (!(details.error instanceof ApiError) || details.error.status !== 401)
    ? details.error.message || "Checkout không khả dụng."
    : message;
  return (
    <section className="checkout-shell">
      <Script src="https://js.braintreegateway.com/web/3.147.0/js/client.min.js" strategy="afterInteractive" onLoad={() => setScriptsLoaded((value) => value + 1)} />
      <Script src="https://js.braintreegateway.com/web/3.147.0/js/hosted-fields.min.js" strategy="afterInteractive" onLoad={() => setScriptsLoaded((value) => value + 1)} />
      <p className="eyebrow">Braintree Sandbox</p>
      <h1>Thanh toán thử nghiệm</h1>
      {details.data && <p className="checkout-total">Tổng tiền: {details.data.amount.toLocaleString("vi-VN")} {details.data.currency}</p>}
      <form className="payment-form" onSubmit={pay}>
        <label>Số thẻ<div id="card-number" className="hosted-field" /></label>
        <div className="payment-form-row">
          <label>Hết hạn<div id="expiration-date" className="hosted-field" /></label>
          <label>CVV<div id="cvv" className="hosted-field" /></label>
        </div>
        <button className="primary-action payment-submit" disabled={!fieldsReady || submitting}>{submitting ? "Đang xử lý…" : "Thanh toán sandbox"}</button>
      </form>
      <p className="checkout-message" role="status">{visibleMessage}</p>
      <p className="sandbox-note">Dữ liệu thẻ đi thẳng vào iframe của Braintree; backend chỉ nhận payment nonce.</p>
    </section>
  );
}
