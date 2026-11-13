"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { catalogApi, catalogKeys } from "@/api/catalog/queries";
import { ProductCard } from "@/components/catalog/product-card";
import { EmptyState, ErrorState, ProductGridSkeleton } from "@/components/ui/async-state";

type Props={kind:"brands"|"categories";slug:string};
const categoryShortcuts=["Bàn phím cơ","Không dây","Gaming","Low-profile"];
const brandShortcuts=["K Series","Q Series","V Series","Low Profile"];

export function TaxonomyLandingScreen({kind,slug}:Props){
 const taxonomy=useQuery({queryKey:catalogKeys.taxonomy(kind,slug),queryFn:()=>catalogApi.taxonomy(kind,slug)});
 const id=taxonomy.data?.id;
 const params=kind==="brands"?{brandId:id,size:8,sort:"UPDATED_DESC" as const}:{categoryId:id,size:8,sort:"UPDATED_DESC" as const};
 const products=useQuery({queryKey:catalogKeys.productList(params),queryFn:()=>catalogApi.listProducts(params),enabled:Boolean(id)});
 if(taxonomy.isPending)return <div className="taxonomy-loading container"><span className="skeleton detail-title-skeleton"/><ProductGridSkeleton count={4}/></div>;
 if(taxonomy.isError)return <section className="product-error container"><h1>Không tìm thấy trang này</h1><p>Danh mục hoặc thương hiệu không tồn tại.</p><Link className="button primary" href="/san-pham">Xem tất cả sản phẩm</Link></section>;
 const shortcuts=kind==="brands"?brandShortcuts:categoryShortcuts;
 return <div className="taxonomy-page"><section className="taxonomy-hero"><div className="container taxonomy-hero-grid"><div><nav className="breadcrumb" aria-label="Breadcrumb"><Link href="/">Trang chủ</Link><span>/</span><span>{kind==="brands"?"Thương hiệu":"Danh mục"}</span><span>/</span><span>{taxonomy.data.name}</span></nav><p className="eyebrow">{kind==="brands"?"Thương hiệu chính hãng":"Danh mục sản phẩm"}</p><h1>{taxonomy.data.name}</h1><p>{kind==="brands"?`Khám phá các sản phẩm ${taxonomy.data.name} được tuyển chọn cho góc làm việc hiện đại.`:`Tìm thiết bị ${taxonomy.data.name.toLocaleLowerCase("vi-VN")} phù hợp với cách bạn làm việc và giải trí.`}</p><a className="button primary" href="#taxonomy-products">Khám phá sản phẩm</a></div><div className="taxonomy-visual"><span>{taxonomy.data.name}</span></div></div></section>
 <section className="section container"><div className="shortcut-grid">{shortcuts.map((item,index)=><a href="#taxonomy-products" key={item}><span>{String(index+1).padStart(2,"0")}</span><h2>{item}</h2><p>{kind==="brands"?"Khám phá dòng sản phẩm":"Lọc nhanh theo nhu cầu"}</p></a>)}</div></section>
 <section className="section section-tint" id="taxonomy-products"><div className="container"><div className="section-heading"><div><p className="eyebrow">Bộ sưu tập</p><h2>Sản phẩm {taxonomy.data.name}</h2><p>{products.data?`${products.data.totalElements} sản phẩm đang hoạt động`:"Đang đồng bộ từ Catalog Service"}</p></div><Link href={`/san-pham?${kind==="brands"?"brandId":"categoryId"}=${taxonomy.data.id}`}>Xem toàn bộ →</Link></div>{products.isPending?<ProductGridSkeleton count={8}/>:products.isError?<ErrorState onRetry={()=>void products.refetch()}/>:products.data.items.length===0?<EmptyState title="Chưa có sản phẩm" description="Các sản phẩm thuộc nhóm này sẽ sớm được cập nhật."/>:<div className="product-grid">{products.data.items.map(product=><ProductCard product={product} key={product.productId}/>)}</div>}</div></section></div>;
}
