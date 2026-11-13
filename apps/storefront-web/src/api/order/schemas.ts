import { z } from "zod";

export const shippingAddressSchema=z.object({
 recipientName:z.string().trim().min(2,"Nhập tên người nhận").max(120),
 phone:z.string().trim().regex(/^(\+84|0)\d{9,10}$/, "Số điện thoại không hợp lệ"),
 line1:z.string().trim().min(5,"Nhập địa chỉ cụ thể").max(200),
 line2:z.string().trim().max(200),
 ward:z.string().trim().min(2,"Nhập phường/xã").max(100),
 district:z.string().trim().min(2,"Nhập quận/huyện").max(100),
 province:z.string().trim().min(2,"Nhập tỉnh/thành phố").max(100),
 countryCode:z.literal("VN"),
});

export type ShippingAddress=z.infer<typeof shippingAddressSchema>;

export const orderCommandResponseSchema=z.object({orderId:z.string().uuid(),idempotentReplay:z.boolean()});
export type OrderCommandResponse=z.infer<typeof orderCommandResponseSchema>;

export const orderStatusSchema=z.enum(["PENDING","STOCK_RESERVED","PAYMENT_PENDING","PAID","CONFIRMED","CANCELLING","CANCELLED","PAYMENT_FAILED","REFUNDED","PAYMENT_RECOVERY_REQUIRED"]);
const orderLineSchema=z.object({productId:z.string().uuid(),skuId:z.string().uuid(),productName:z.string(),skuCode:z.string(),optionValues:z.record(z.string(),z.string()),unitPrice:z.number().int().nonnegative(),currency:z.literal("VND"),quantity:z.number().int().positive()});
export const orderSchema=z.object({
 orderId:z.string().uuid(),orderNumber:z.string(),lines:z.array(orderLineSchema),shippingAddress:shippingAddressSchema,
 subtotalAmount:z.number().int().nonnegative(),shippingFee:z.number().int().nonnegative(),discountAmount:z.number().int().nonnegative(),totalAmount:z.number().int().nonnegative(),currency:z.literal("VND"),status:orderStatusSchema,
 paymentUrl:z.string().nullable(),paymentReference:z.string().nullable(),refundedAmount:z.number().int().nonnegative(),lastRefundReference:z.string().nullable(),failureReason:z.string().nullable(),cancellationReason:z.string().nullable(),version:z.number().int().nonnegative(),createdAt:z.string().datetime(),updatedAt:z.string().datetime(),
});
export const orderPageSchema=z.object({content:z.array(orderSchema),page:z.number().int().nonnegative(),size:z.number().int().positive(),totalElements:z.number().int().nonnegative(),totalPages:z.number().int().nonnegative()});
export type Order=z.infer<typeof orderSchema>;
