"use client";

import Link from "next/link";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { useRouter } from "next/navigation";
import { shippingAddressSchema, type ShippingAddress } from "@/api/order/schemas";
import { useCheckout } from "@/features/checkout/checkout-provider";
import { CheckoutSteps } from "@/features/checkout/checkout-steps";

const fields: [keyof ShippingAddress, string, string?][] = [
  ["recipientName", "Tên người nhận", "Nguyễn Minh Anh"],
  ["phone", "Số điện thoại", "0901234567"],
  ["line1", "Địa chỉ", "123 Nguyễn Huệ"],
  ["line2", "Căn hộ, tòa nhà (không bắt buộc)", "Tầng 5"],
  ["ward", "Phường/Xã", "Phường Bến Nghé"],
  ["district", "Quận/Huyện", "Quận 1"],
  ["province", "Tỉnh/Thành phố", "TP. Hồ Chí Minh"],
];

export function ShippingScreen() {
  const router = useRouter();
  const checkout = useCheckout();
  const form = useForm<ShippingAddress>({
    resolver: zodResolver(shippingAddressSchema),
    defaultValues: checkout.address ?? { recipientName: "", phone: "", line1: "", line2: "", ward: "", district: "", province: "", countryCode: "VN" },
  });
  const submit = form.handleSubmit((address) => { checkout.setAddress(address); router.push("/checkout/thanh-toan"); });

  return <div className="checkout-page container">
    <CheckoutSteps current={1} />
    <div className="checkout-title"><p className="eyebrow">Bước 2</p><h1>Địa chỉ giao hàng</h1><p>Nhập thông tin người nhận để chúng tôi giao hàng chính xác.</p></div>
    <form className="shipping-form" onSubmit={submit} noValidate>
      <div className="form-card">
        <h2>Thông tin người nhận</h2>
        {Object.keys(form.formState.errors).length > 0 && <div className="checkout-alert danger" role="alert">Vui lòng kiểm tra các trường được đánh dấu bên dưới.</div>}
        <div className="field-grid">
          {fields.map(([name, label, placeholder]) => <label className={name === "line1" || name === "line2" ? "field-wide" : ""} key={name}>{label}{name !== "line2" && <span aria-hidden="true"> *</span>}<input {...form.register(name)} placeholder={placeholder} autoComplete={name === "recipientName" ? "name" : name === "phone" ? "tel" : name === "line1" ? "street-address" : "address-level2"} />{form.formState.errors[name] && <small role="alert">{form.formState.errors[name]?.message}</small>}</label>)}
          <label>Quốc gia<input value="Việt Nam" disabled /><input type="hidden" {...form.register("countryCode")} /></label>
        </div>
      </div>
      <aside className="form-actions"><Link className="button secondary" href="/checkout/kiem-tra">← Quay lại</Link><button className="button primary" type="submit">Tiếp tục đến thanh toán</button></aside>
    </form>
  </div>;
}
