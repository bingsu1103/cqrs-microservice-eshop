export default function HomePage() {
  return (
    <section className="hero">
      <p className="eyebrow">Chuột · Bàn phím · Màn hình · Phụ kiện</p>
      <h1>Thiết bị công nghệ dành cho góc làm việc của bạn.</h1>
      <p>Storefront và BFF đã sẵn sàng kết nối Catalog qua API Gateway.</p>
      <a className="primary-action" href="/api/auth/login?returnTo=/">Đăng nhập bằng Keycloak</a>
    </section>
  );
}
