export function json(status, payload) {
  return Response.json(payload, { status, headers: { "Cache-Control": "no-store" } });
}

export async function handleRailRequest(method, requestPath, body, origin, token) {
  const version = method === "GET" ? railwayVersion(requestPath) : null;
  if (!version && (method !== "POST" || requestPath !== "/pnr")) {
    return json(404, { error: "NOT_FOUND" });
  }
  try {
    let pnr = "";
    if (!version) {
      for await (const chunk of body ?? []) {
        if (pnr.length + chunk.byteLength > 10) return json(400, { error: "INVALID_PNR" });
        pnr += new TextDecoder().decode(chunk);
      }
      if (!/^\d{10}$/.test(pnr)) return json(400, { error: "INVALID_PNR" });
    }

    const path = version ? requestPath.replace(/^\/v2\//, "/") : `/pnr/${pnr}`;
    const upstream = await fetch(new URL(`/api/${version ?? "v1"}${path}`, origin), {
      headers: { Authorization: `Bearer ${token}` },
      redirect: "error",
      signal: AbortSignal.timeout(15_000),
    });
    if (!upstream.ok) {
      if (version && path.includes("/live/") && upstream.status === 400) {
        const body = await upstream.json().catch(() => null);
        if (typeof body?.error === "string" && /^Train data not available\b/i.test(body.error)) {
          return json(404, { error: "NO_LIVE_REPORT" });
        }
      }
      const status = [400, 404, 429].includes(upstream.status) ? upstream.status : 502;
      return json(status, { error: version ? "TRACK_LOOKUP_FAILED" : "PNR_CHECK_FAILED" });
    }
    const result = await upstream.json();
    if (result.success !== true || result.data == null || (!version && String(result.data.pnr) !== pnr)) {
      return json(502, { error: "INVALID_RESPONSE" });
    }
    return json(200, { success: true, data: result.data });
  } catch {
    return json(502, { error: "RAILKIT_SERVICE_UNAVAILABLE" });
  }
}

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
