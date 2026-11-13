import { SystemState } from "@/components/system/system-state";

export default async function AuthErrorPage({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const { correlationId } = await searchParams;
  return <SystemState correlationId={typeof correlationId === "string" ? correlationId : undefined} state="auth"/>;
}
