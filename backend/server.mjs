import { createServer } from "node:http";
import { readFileSync } from "node:fs";

const properties = readFileSync(new URL("../local.properties", import.meta.url), "utf8");
const origin = new URL(properties.match(/^\s*railkit\.api\s*=\s*(\S+)/m)?.[1]);
const token = process.env.RAILKIT_CLIENT_TOKEN?.trim();
if (origin.protocol !== "https:" || !token) {
  throw new Error("Set railkit.api to an HTTPS origin and provide RAILKIT_CLIENT_TOKEN.");
}

function send(response, status, payload) {
  response.writeHead(status, {
    "Content-Type": "application/json",
    "Cache-Control": "no-store",
  });
  response.end(JSON.stringify(payload));
}

createServer(async (request, response) => {
  const version = request.method === "GET" ? railwayVersion(request.url) : null;
  if (!version && (request.method !== "POST" || request.url !== "/pnr")) {
    return send(response, 404, { error: "NOT_FOUND" });
  }
  try {
    let pnr = "";
    if (!version) {
      for await (const chunk of request.iterator({ destroyOnReturn: false })) {
        pnr += chunk.toString();
        if (pnr.length > 10) {
          request.resume();
          return send(response, 400, { error: "INVALID_PNR" });
        }
      }
      if (!/^\d{10}$/.test(pnr)) return send(response, 400, { error: "INVALID_PNR" });
    }

    const path = version ? request.url.replace(/^\/v2\//, "/") : `/pnr/${pnr}`;
    const upstream = await fetch(new URL(`/api/${version ?? "v1"}${path}`, origin), {
      headers: { Authorization: `Bearer ${token}` },
      redirect: "error",
      signal: AbortSignal.timeout(15_000),
    });
    if (!upstream.ok) {
      if (version && path.includes("/live/") && upstream.status === 400) {
        const body = await upstream.json().catch(() => null);
        if (typeof body?.error === "string" && /^Train data not available\b/i.test(body.error)) {
          return send(response, 404, { error: "NO_LIVE_REPORT" });
        }
      }
      const status = [400, 404, 429].includes(upstream.status) ? upstream.status : 502;
      return send(response, status, { error: version ? "TRACK_LOOKUP_FAILED" : "PNR_CHECK_FAILED" });
    }
    const body = await upstream.json();
    if (body.success !== true || body.data == null || (!version && String(body.data.pnr) !== pnr)) {
      return send(response, 502, { error: "INVALID_RESPONSE" });
    }
    send(response, 200, { success: true, data: body.data });
  } catch {
    send(response, 502, { error: "RAILKIT_SERVICE_UNAVAILABLE" });
  }
}).listen(8787, "127.0.0.1");

function railwayVersion(path) {
  if (/^\/v2\/trains\/\d{5}\/live\/\d{2}-\d{2}-\d{4}$/.test(path)) return "v2";
  if (/^\/trains\/\d{5}\/(?:info|delays|live\/\d{2}-\d{2}-\d{4})$/.test(path) ||
      /^\/trains\/between\/[A-Z0-9]+\/[A-Z0-9]+$/.test(path) ||
      /^\/stations\/[A-Z0-9]+\/(?:live\?hrs=8|amenities)$/.test(path) ||
      path === "/trains/cancelled" ||
      /^\/seats\/\d{5}\/[A-Z0-9]+\/[A-Z0-9]+\/\d{2}-\d{2}-\d{4}\/(?:1A|2A|3A|3E|CC|EC|EA|FC|SL|2S|VS|CH|HS|VC|VA)\/(?:GN|TQ|LD|SS)$/.test(path) ||
      /^\/fare\/\d{5}\/\d{2}-\d{2}-\d{4}\/[A-Z0-9]+\/[A-Z0-9]+\/(?:1A|2A|3A|3E|CC|EC|EA|FC|SL|2S|VS|CH|HS|VC|VA)\/(?:GN|TQ|LD|SS)$/.test(path)) return "v1";
  return null;
}
