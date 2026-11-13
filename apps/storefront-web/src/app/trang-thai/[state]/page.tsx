import { notFound } from "next/navigation";
import { SystemState } from "@/components/system/system-state";
const states = { "bao-tri": "maintenance", offline: "offline", "gioi-han": "rate-limited" } as const;
export default async function StatePage({ params }: { params: Promise<{ state: string }> }) { const { state } = await params; const value = states[state as keyof typeof states]; if (!value) notFound(); return <SystemState state={value}/>; }
