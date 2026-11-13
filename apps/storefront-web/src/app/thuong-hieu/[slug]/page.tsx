import type { Metadata } from "next";
import { TaxonomyLandingScreen } from "@/features/catalog/taxonomy-landing-screen";
export const metadata:Metadata={title:"Thương hiệu"};
export default async function BrandPage({params}:{params:Promise<{slug:string}>}){const {slug}=await params;return <TaxonomyLandingScreen kind="brands" slug={slug}/>}
