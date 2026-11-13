import { z } from "zod";

export const sessionSchema=z.discriminatedUnion("authenticated",[
 z.object({authenticated:z.literal(false),user:z.null()}),
 z.object({authenticated:z.literal(true),user:z.object({subject:z.string(),username:z.string().optional(),email:z.string().email().optional(),name:z.string().optional(),roles:z.array(z.string())})}),
]);
export const authKeys={session:["auth","session"] as const};
export const authApi={session:async()=>{const response=await fetch("/api/auth/session",{cache:"no-store"});if(!response.ok)throw new Error("Không thể kiểm tra phiên đăng nhập");return sessionSchema.parse(await response.json())}};
