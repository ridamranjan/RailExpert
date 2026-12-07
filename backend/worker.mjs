import { handleRailRequest, json } from "./adapter.mjs";

export default {
  async fetch(request, env, ctx) {
    if (!ctx.access) {
      return json(403, { error: "ACCESS_REQUIRED" });
    }

    const origin = URL.parse(env.RAILKIT_API_ORIGIN ?? "");
    const token = env.RAILKIT_CLIENT_TOKEN?.trim();
    if (origin?.protocol !== "https:" || !token) {
      return json(503, { error: "ADAPTER_NOT_CONFIGURED" });
    }

    const { pathname, search } = new URL(request.url);
    return handleRailRequest(request.method, pathname + search, request.body, origin, token);
  },
};
