import { z } from "zod";
import { apiRequest } from "@/api/core/client";

const overviewSchema = z.object({ checkedAt: z.string().datetime(), services: z.array(z.object({ service: z.string(), status: z.enum(["UP", "DOWN"]), latencyMs: z.number().int().nonnegative() })) });

export const operationsKeys = { overview: ["operations", "overview"] as const };
export const operationsApi = { overview: () => apiRequest({ path: "/api/v1/admin/operations/overview", schema: overviewSchema }) };
