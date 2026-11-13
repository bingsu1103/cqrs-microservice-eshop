import type { Metadata } from "next";
import { CatalogScreen } from "@/features/catalog/catalog-screen";
import { catalogSearchSchema } from "@/features/catalog/catalog-search";

export const metadata: Metadata = { title: "Sản phẩm", description: "Khám phá thiết bị công nghệ chính hãng tại Technology Eshop." };

export default async function ProductsPage({ searchParams }: { searchParams: Promise<Record<string, string | string[] | undefined>> }) {
  const raw = await searchParams;
  const single = Object.fromEntries(Object.entries(raw).map(([key,value])=>[key,Array.isArray(value)?value[0]:value]));
  return <CatalogScreen params={catalogSearchSchema.parse(single)}/>;
}
