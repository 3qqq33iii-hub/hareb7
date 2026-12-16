import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";
import { importPKCS8, importX509, jwtVerify, SignJWT } from "https://esm.sh/jose@5.9.6";

const PROJECT_ID = "hareb77-2e2e0";
const ADMIN_EMAIL = "harib1store@gmail.com";
const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { ...corsHeaders, "Content-Type": "application/json" } });

async function verifyFirebaseToken(token: string) {
  const encodedHeader = token.split(".")[0];
  if (!encodedHeader) throw new Error("رمز Firebase غير صالح");
  const header = JSON.parse(atob(encodedHeader.replace(/-/g, "+").replace(/_/g, "/")));
  if (!header.kid) throw new Error("رمز Firebase غير صالح");
  const certResponse = await fetch("https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com");
  if (!certResponse.ok) throw new Error("تعذر التحقق من شهادة Firebase");
  const certs = await certResponse.json();
  const cert = certs[header.kid];
  if (!cert) throw new Error("شهادة Firebase غير معروفة");
  const key = await importX509(cert, "RS256");
  const { payload } = await jwtVerify(token, key, {
    issuer: `https://securetoken.google.com/${PROJECT_ID}`,
    audience: PROJECT_ID,
    algorithms: ["RS256"],
  });
  if (!payload.sub || typeof payload.email !== "string" || payload.email_verified !== true) {
    throw new Error("يلزم تسجيل الدخول بحساب Firebase موثق");
  }
  return { uid: payload.sub, email: payload.email.toLowerCase() };
}

async function googleAccessToken(service: Record<string, string>) {
  const key = await importPKCS8(service.private_key, "RS256");
  const now = Math.floor(Date.now() / 1000);
  const assertion = await new SignJWT({ scope: "https://www.googleapis.com/auth/identitytoolkit" })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(service.client_email)
    .setSubject(service.client_email)
    .setAudience("https://oauth2.googleapis.com/token")
    .setIssuedAt(now)
    .setExpirationTime(now + 3600)
    .sign(key);
  const response = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  const data = await response.json();
  if (!response.ok || !data.access_token) throw new Error("تعذر الحصول على صلاحية Firebase Admin");
  return data.access_token as string;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);
  try {
    const authHeader = req.headers.get("Authorization") ?? "";
    const token = authHeader.startsWith("Bearer ") ? authHeader.slice(7) : "";
    if (!token) return json({ error: "يلزم تسجيل الدخول" }, 401);

    const caller = await verifyFirebaseToken(token);
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !serviceRoleKey) throw new Error("إعدادات Supabase الخادمية غير مكتملة");
    const admin = createClient(supabaseUrl, serviceRoleKey);
    const { data: staff, error: staffError } = await admin
      .from("app_staff").select("role,active").eq("email", caller.email).eq("active", true).maybeSingle();
    if (staffError || caller.email !== ADMIN_EMAIL || staff?.role !== "admin") {
      return json({ error: "هذه الخدمة متاحة للأدمن العام فقط" }, 403);
    }

    const serviceText = Deno.env.get("FIREBASE_SERVICE_ACCOUNT");
    if (!serviceText) throw new Error("سر FIREBASE_SERVICE_ACCOUNT غير موجود في Edge Functions");
    const service = JSON.parse(serviceText);
    if (service.project_id !== PROJECT_ID || !service.private_key || !service.client_email) {
      throw new Error("بيانات Firebase Service Account لا تطابق مشروع Hareb77");
    }
    const googleToken = await googleAccessToken(service);
    const body = await req.json();
    const action = body?.action;

    if (action === "list_users") {
      const users: Record<string, unknown>[] = [];
      let pageToken = "";
      do {
        const url = new URL(`https://identitytoolkit.googleapis.com/v1/projects/${PROJECT_ID}/accounts:batchGet`);
        url.searchParams.set("maxResults", "1000");
        if (pageToken) url.searchParams.set("pageToken", pageToken);
        const response = await fetch(url, { headers: { Authorization: `Bearer ${googleToken}` } });
        const data = await response.json();
        if (!response.ok) throw new Error(data.error?.message ?? "تعذر جلب المستخدمين من Firebase");
        for (const account of (data.users ?? [])) {
          users.push({
            uid: account.localId,
            email: account.email ?? "",
            displayName: account.displayName ?? "",
            disabled: account.disabled ?? false,
            emailVerified: account.emailVerified ?? false,
            createdAt: account.createdAt ?? null,
            lastLoginAt: account.lastLoginAt ?? null,
          });
        }
        pageToken = data.nextPageToken ?? "";
      } while (pageToken);

      const [{ data: profiles, error: profilesError }, { data: staffRows, error: staffRowsError }] = await Promise.all([
        admin.from("profiles").select("firebase_uid,full_name,phone,is_restricted,restrict_posting,restrict_messaging,verified_badge,is_deleted"),
        admin.from("app_staff").select("email,role,active"),
      ]);
      if (profilesError || staffRowsError) throw new Error("تعذر تحميل بيانات المستخدمين من Supabase");
      const profileByUid = new Map((profiles ?? []).map((row: any) => [row.firebase_uid, row]));
      const staffByEmail = new Map((staffRows ?? []).map((row: any) => [row.email, row]));
      return json({ users: users.map((user: any) => ({
        ...user,
        profile: profileByUid.get(user.uid) ?? null,
        staff: staffByEmail.get(String(user.email).toLowerCase()) ?? null,
      })) });
    }

    const targetUid = String(body?.uid ?? "").trim();
    const targetEmail = String(body?.email ?? "").trim().toLowerCase();
    if (!targetUid || !targetEmail) return json({ error: "بيانات المستخدم المستهدف ناقصة" }, 400);
    if (targetEmail === ADMIN_EMAIL) return json({ error: "لا يمكن تعديل أو حذف حساب الأدمن العام" }, 403);

    if (action === "update_moderation") {
      const patch = {
        is_restricted: body.is_restricted === true,
        restrict_posting: body.ad_publishing_restricted === true,
        restrict_messaging: body.messaging_restricted === true,
        verified_badge: body.verified_badge === true,
        moderation_updated_at: new Date().toISOString(),
        moderation_updated_by_email: caller.email,
      };
      const { error } = await admin.from("profiles").update(patch).eq("firebase_uid", targetUid);
      if (error) throw error;
      return json({ success: true });
    }

    if (action === "set_role") {
      const role = body.role;
      if (!["supervisor", "monitor", "assistant", null].includes(role)) {
        return json({ error: "الدور المطلوب غير مسموح" }, 400);
      }
      if (role === null) {
        const { error } = await admin.from("app_staff").delete().eq("email", targetEmail);
        if (error) throw error;
      } else {
        const { error } = await admin.from("app_staff").upsert({
          email: targetEmail, role, active: true, created_by_email: caller.email, updated_at: new Date().toISOString(),
        }, { onConflict: "email" });
        if (error) throw error;
      }
      return json({ success: true });
    }

    if (action === "delete_user") {
      const response = await fetch(`https://identitytoolkit.googleapis.com/v1/projects/${PROJECT_ID}/accounts:delete`, {
        method: "POST",
        headers: { Authorization: `Bearer ${googleToken}`, "Content-Type": "application/json" },
        body: JSON.stringify({ localId: targetUid }),
      });
      const data = await response.json();
      if (!response.ok && !String(data.error?.message ?? "").includes("USER_NOT_FOUND")) {
        throw new Error(data.error?.message ?? "تعذر حذف حساب Firebase");
      }
      // This action deletes only Firebase Auth credentials. Supabase user data is intentionally preserved.
      return json({ success: true, authAccountDeleted: true, relatedAppDataPreserved: true });
    }

    return json({ error: "إجراء غير معروف" }, 400);
  } catch (error) {
    return json({ error: error instanceof Error ? error.message : "حدث خطأ غير متوقع" }, 400);
  }
});


