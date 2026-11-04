export default async function AuthErrorPage({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const { code } = await searchParams;
  return (
    <section className="hero">
      <p className="eyebrow">Authentication error</p>
      <h1>Không thể hoàn tất đăng nhập.</h1>
      <p>Mã lỗi: {typeof code === "string" ? code : "unknown"}</p>
      <a className="primary-action" href="/api/auth/login?returnTo=/">Thử lại</a>
    </section>
  );
}
