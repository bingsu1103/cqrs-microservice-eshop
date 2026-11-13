import "server-only";
import { createClient, type RedisClientType } from "redis";
import { appConfig } from "./config";

let client: RedisClientType | undefined;
let connecting: Promise<RedisClientType> | undefined;

export async function redis(): Promise<RedisClientType> {
  if (client?.isReady) return client;
  if (!connecting) {
    const config = appConfig();
    const next = createClient({
      url: config.redisUrl,
      socket: {
        connectTimeout: 3_000,
        reconnectStrategy: config.production ? (retries) => Math.min(100 * 2 ** retries, 3_000) : false,
      },
    });
    next.on("error", (error) => console.error("Redis connection error", error));
    connecting = next.connect().then(() => {
      client = next as RedisClientType;
      return client;
    }).finally(() => { connecting = undefined; });
  }
  return connecting;
}
