import { apiRequest } from "@/api/core/client";
import { orderCommandResponseSchema, type ShippingAddress } from "@/api/order/schemas";

export const orderApi={
 create:(shippingAddress:ShippingAddress)=>apiRequest({path:"/api/v1/orders",method:"POST",body:{shippingAddress},schema:orderCommandResponseSchema}),
};
