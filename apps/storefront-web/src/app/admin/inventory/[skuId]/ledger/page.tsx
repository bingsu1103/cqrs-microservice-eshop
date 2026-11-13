import { StockLedgerScreen } from "@/features/admin/stock-ledger-screen";
export default async function LedgerPage({ params }: { params: Promise<{ skuId: string }> }) { const { skuId } = await params; return <StockLedgerScreen initialSkuId={skuId}/>; }
