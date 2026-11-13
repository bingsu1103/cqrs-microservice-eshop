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
