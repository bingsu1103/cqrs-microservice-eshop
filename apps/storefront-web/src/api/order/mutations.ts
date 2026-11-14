import { apiRequest } from "@/api/core/client";
import { orderCommandResponseSchema, orderPageSchema, orderSchema, type ShippingAddress } from "@/api/order/schemas";
import { z } from "zod";

export type AdminOrderListParams={status?:string;q?:string;createdFrom?:string;createdTo?:string;page?:number;size?:number};
export const orderKeys={all:["orders"] as const,list:(page=0,status?:string)=>["orders","list",page,status] as const,detail:(id:string)=>["orders","detail",id] as const,adminList:(params:AdminOrderListParams)=>["orders","admin","list",params] as const,adminDetail:(id:string)=>["orders","admin","detail",id] as const};

export const orderApi={
 create:(shippingAddress:ShippingAddress)=>apiRequest({path:"/api/v1/orders",method:"POST",body:{shippingAddress},schema:orderCommandResponseSchema}),
 list:(page=0,size=20,status?:string)=>apiRequest({path:"/api/v1/orders",search:{page,size,status},schema:orderPageSchema}),
 detail:(id:string)=>apiRequest({path:`/api/v1/orders/${encodeURIComponent(id)}`,schema:orderSchema}),
 cancel:(id:string)=>apiRequest({path:`/api/v1/orders/${encodeURIComponent(id)}/cancel`,method:"POST",schema:orderCommandResponseSchema}),
 adminList:(params:AdminOrderListParams)=>apiRequest({path:"/api/v1/admin/orders",search:params,schema:orderPageSchema}),
 adminDetail:(id:string)=>apiRequest({path:`/api/v1/admin/orders/${encodeURIComponent(id)}`,schema:orderSchema}),
 forceCancel:(id:string,reason:string)=>apiRequest({path:`/api/v1/admin/orders/${encodeURIComponent(id)}/force-cancel`,method:"POST",body:{reason},schema:orderCommandResponseSchema}),
 rebuildProjection:()=>apiRequest({path:"/api/v1/admin/orders/projections/rebuild",method:"POST",schema:z.object({orders:z.number().int().nonnegative(),replayedEvents:z.number().int().nonnegative()}),timeoutMs:60_000}),
};
