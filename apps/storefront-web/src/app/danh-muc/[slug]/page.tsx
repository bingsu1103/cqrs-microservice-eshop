import type { Metadata } from "next";
import { TaxonomyLandingScreen } from "@/features/catalog/taxonomy-landing-screen";
export const metadata:Metadata={title:"Danh mục sản phẩm"};
export default async function CategoryPage({params}:{params:Promise<{slug:string}>}){const {slug}=await params;return <TaxonomyLandingScreen kind="categories" slug={slug}/>}
