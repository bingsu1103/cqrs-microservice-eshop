import "server-only";
import { createClient, type RedisClientType } from "redis";
import { appConfig } from "./config";

let client: RedisClientType | undefined;
let connecting: Promise<RedisClientType> | undefined;

export async function redis(): Promise<RedisClientType> {
  if (client?.isReady) return client;
  if (!connecting) {
    const next = createClient({ url: appConfig().redisUrl });
    next.on("error", (error) => console.error("Redis connection error", error));
    connecting = next.connect().then(() => {
      client = next as RedisClientType;
      return client;
    }).finally(() => { connecting = undefined; });
  }
  return connecting;
}
