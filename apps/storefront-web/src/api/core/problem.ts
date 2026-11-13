import { z } from "zod";

export const problemDetailsSchema = z.object({
  type: z.string().optional(),
  title: z.string().optional(),
  status: z.number().int().optional(),
  detail: z.string().optional(),
  instance: z.string().optional(),
  error: z.string().optional(),
}).passthrough();

export type ProblemDetails = z.infer<typeof problemDetailsSchema>;

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly problem?: ProblemDetails,
    readonly correlationId?: string,
  ) {
    super(message);
    this.name = "ApiError";
  }
}
