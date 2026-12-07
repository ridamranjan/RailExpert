import { createServer } from "node:http";
import { readFileSync } from "node:fs";
import { handleRailRequest } from "./adapter.mjs";

const origin = railKitOrigin();
const token = process.env.RAILKIT_CLIENT_TOKEN?.trim();
if (!origin || !token) {
  throw new Error("Set RAILKIT_API_ORIGIN or local railkit.api to an HTTPS origin and provide RAILKIT_CLIENT_TOKEN.");
}
const host = process.env.HOST || "127.0.0.1";
const port = Number(process.env.PORT || 8787);
if (!Number.isInteger(port) || port < 1 || port > 65535) {
  throw new Error("PORT must be an integer from 1 to 65535.");
}

function railKitOrigin() {
  let value = process.env.RAILKIT_API_ORIGIN?.trim();
  if (!value) {
    try {
      const properties = readFileSync(new URL("../local.properties", import.meta.url), "utf8");
      value = properties.match(/^\s*railkit\.api\s*=\s*(\S+)/m)?.[1];
    } catch (error) {
      if (error.code !== "ENOENT") throw error;
    }
  }
  const url = URL.parse(value ?? "");
  return url?.protocol === "https:" ? url : null;
}

createServer(async (request, response) => {
  const result = await handleRailRequest(
    request.method, request.url, request.iterator({ destroyOnReturn: false }), origin, token,
  );
  request.resume();
  response.writeHead(result.status, Object.fromEntries(result.headers));
  response.end(Buffer.from(await result.arrayBuffer()));
}).listen(port, host);
