import Link from "next/link";

type State = "404" | "500" | "maintenance" | "offline" | "rate-limited" | "auth";
const content: Record<State, { code: string; eyebrow: string; title: string; description: string; action: string }> = {
  "404": { code: "404", eyebrow: "Không tìm thấy trang", title: "Có vẻ bạn đã đi lạc.", description: "Trang này không tồn tại hoặc đã được chuyển sang địa chỉ khác.", action: "Về trang chủ" },
  "500": { code: "500", eyebrow: "Lỗi hệ thống", title: "Có điều gì đó chưa ổn.", description: "Chúng tôi chưa thể hoàn tất yêu cầu. Dữ liệu của bạn vẫn được bảo vệ.", action: "Thử lại" },
  maintenance: { code: "⌁", eyebrow: "Bảo trì hệ thống", title: "Chúng tôi sẽ sớm quay lại.", description: "Technology Eshop đang được nâng cấp để phục vụ bạn tốt hơn.", action: "Kiểm tra lại" },
  offline: { code: "↯", eyebrow: "Mất kết nối", title: "Bạn đang ngoại tuyến.", description: "Kiểm tra kết nối Internet rồi thử tải lại trang.", action: "Thử kết nối lại" },
  "rate-limited": { code: "429", eyebrow: "Quá nhiều yêu cầu", title: "Vui lòng chờ một chút.", description: "Hệ thống đang nhận nhiều yêu cầu. Bạn có thể thử lại sau ít phút.", action: "Về trang chủ" },
  auth: { code: "!", eyebrow: "Đăng nhập không thành công", title: "Chưa thể hoàn tất đăng nhập.", description: "Phiên xác thực không hợp lệ hoặc đã hết hạn. Vui lòng thử lại.", action: "Đăng nhập lại" },
};

export function SystemState({ state, correlationId, onRetry }: { state: State; correlationId?: string; onRetry?: () => void }) {
  const value = content[state]; const retry = state === "500" || state === "maintenance" || state === "offline";
  return <section className="system-state"><div className="system-state-visual" aria-hidden="true">{value.code}</div><p className="eyebrow">{value.eyebrow}</p><h1>{value.title}</h1><p>{value.description}</p><div className="system-actions">{retry && onRetry ? <button className="button primary" onClick={onRetry}>{value.action}</button> : state === "auth" ? <Link className="button primary" href="/api/auth/login?returnTo=/">{value.action}</Link> : <Link className="button primary" href="/">{value.action}</Link>}<Link className="button secondary" href="/san-pham">Xem sản phẩm</Link></div>{correlationId && <details><summary>Chi tiết kỹ thuật</summary><p>Correlation ID</p><code>{correlationId}</code></details>}</section>;
}
