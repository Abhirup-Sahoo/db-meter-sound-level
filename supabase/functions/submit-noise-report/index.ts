// Optional Supabase Edge Function template for World Noise Map submission validation.
// Note: The PostgreSQL RPC `public.submit_noise_report` enforces authoritative validation,
// RLS isolation, grid quantization, and per-contributor rate limits inside the database.
// Deploy only after configuring SUPABASE_URL and SUPABASE_ANON_KEY as server env vars.

import { serve } from "https://deno.land/std@0.224.0/http/server.ts";

const HEX64 = /^[a-f0-9]{64}$/;

serve(async (req: Request): Promise<Response> => {
  if (req.method !== "POST") {
    return new Response(JSON.stringify({ error: "method_not_allowed" }), {
      status: 405,
      headers: { "content-type": "application/json" },
    });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const supabaseAnonKey = Deno.env.get("SUPABASE_ANON_KEY");
  if (!supabaseUrl || !supabaseAnonKey) {
    return new Response(JSON.stringify({ error: "backend_unconfigured" }), {
      status: 503,
      headers: { "content-type": "application/json" },
    });
  }

  let body: Record<string, unknown>;
  try {
    const text = await req.text();
    if (text.length > 8192) {
      return new Response(JSON.stringify({ error: "payload_too_large" }), {
        status: 413,
        headers: { "content-type": "application/json" },
      });
    }
    body = JSON.parse(text);
  } catch {
    return new Response(JSON.stringify({ error: "invalid_json" }), {
      status: 400,
      headers: { "content-type": "application/json" },
    });
  }

  const hash = String(body.p_contributor_hash ?? "");
  const lat = Number(body.p_coarse_lat);
  const lon = Number(body.p_coarse_lon);
  const db = Number(body.p_estimated_db);
  const weighting = String(body.p_weighting_mode ?? "");

  if (
    !HEX64.test(hash) ||
    !Number.isFinite(lat) || lat < -85 || lat > 85 ||
    !Number.isFinite(lon) || lon < -180 || lon > 180 ||
    !Number.isFinite(db) || db < 15 || db > 140 ||
    (weighting !== "A" && weighting !== "Z")
  ) {
    return new Response(JSON.stringify({ error: "invalid_report_fields" }), {
      status: 400,
      headers: { "content-type": "application/json" },
    });
  }

  const upstream = await fetch(`${supabaseUrl}/rest/v1/rpc/submit_noise_report`, {
    method: "POST",
    headers: {
      "content-type": "application/json",
      apikey: supabaseAnonKey,
      Authorization: `Bearer ${supabaseAnonKey}`,
    },
    body: JSON.stringify(body),
  });

  const responseText = await upstream.text();
  if (upstream.status === 400 && responseText.includes("rate_limit_exceeded")) {
    return new Response(JSON.stringify({ error: "rate_limit_exceeded" }), {
      status: 429,
      headers: { "content-type": "application/json" },
    });
  }

  return new Response(responseText, {
    status: upstream.status,
    headers: { "content-type": "application/json" },
  });
});
