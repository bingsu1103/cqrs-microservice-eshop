import { apiRequest } from "@/api/core/client";
import { orderCommandResponseSchema, orderPageSchema, orderSchema, type ShippingAddress } from "@/api/order/schemas";
import { z } from "zod";

export const orderKeys={all:["orders"] as const,list:(page=0)=>["orders","list",page] as const,detail:(id:string)=>["orders","detail",id] as const};

export const orderApi={
 create:(shippingAddress:ShippingAddress)=>apiRequest({path:"/api/v1/orders",method:"POST",body:{shippingAddress},schema:orderCommandResponseSchema}),
 list:(page=0,size=20)=>apiRequest({path:"/api/v1/orders",search:{page,size},schema:orderPageSchema}),
 detail:(id:string)=>apiRequest({path:`/api/v1/orders/${encodeURIComponent(id)}`,schema:orderSchema}),
 cancel:(id:string)=>apiRequest({path:`/api/v1/orders/${encodeURIComponent(id)}/cancel`,method:"POST",schema:orderCommandResponseSchema}),
 rebuildProjection:()=>apiRequest({path:"/api/v1/admin/orders/projections/rebuild",method:"POST",schema:z.object({orders:z.number().int().nonnegative(),replayedEvents:z.number().int().nonnegative()}),timeoutMs:60_000}),
};
