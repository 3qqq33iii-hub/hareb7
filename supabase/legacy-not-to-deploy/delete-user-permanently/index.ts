// Supabase Edge Function: delete-user-permanently
// Protected for the primary/verified admin ('admin' role only).
// Guarantees zero partial data loss on any step failure via:
// 1. Preflight checks (Firebase Admin config + OAuth token + Auth lookup + full Postgres/Firestore snapshots) BEFORE mutating anything
// 2. Atomic Postgres purge via public.admin_purge_user_supabase RPC (or snapshot-protected ordered deletes)
// 3. Automatic compensating rollback of Postgres & Firestore snapshots if any downstream step (Firestore / Firebase Auth) fails
// 4. Storage cleanup (${uid}/ only) executed ONLY AFTER DB, Firestore, and Firebase Auth all succeed
// 5. Safe Dry Run mode (`dryRun: true`) that inspects without mutating any data

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";
import { createRemoteJWKSet, jwtVerify, SignJWT, importPKCS8 } from "https://esm.sh/jose@5.9.6";

const FIREBASE_PROJECT_ID = "hareb77-2e2e0";
const FIRESTORE_DATABASE_ID = "ai-studio-android-05587671-c3d2-4ae9-8bc4-03b6f448ea11";
const PRIMARY_ADMIN_EMAIL = "harib1store@gmail.com";
const BUCKET = "ads-images";

const FIREBASE_JWKS = createRemoteJWKSet(
  new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com")
);

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

interface StepResult {
  step: string;
  status: "completed" | "skipped" | "failed" | "planned" | "rolled_back";
  count?: number;
  detail?: string;
}

interface FirestoreDocumentSnapshot {
  name: string;
  fields?: Record<string, unknown>;
}

interface PostgresSnapshot {
  profileRows: Record<string, unknown>[];
  staffRows: Record<string, unknown>[];
  adsRows: Record<string, unknown>[];
  statusRows: Record<string, unknown>[];
  statusViewRows: Record<string, unknown>[];
  supportRows: Record<string, unknown>[];
}

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

function extractScopedUserStoragePath(publicUrl: string, targetUid: string): string | null {
  if (!targetUid) return null;
  const marker = `/storage/v1/object/public/${BUCKET}/`;
  const idx = publicUrl.indexOf(marker);
  if (idx === -1) return null;
  const rawPath = publicUrl.slice(idx + marker.length).split("?")[0];
  let decodedPath = rawPath;
  try {
    decodedPath = decodeURIComponent(rawPath);
  } catch {
    decodedPath = rawPath;
  }
  const normalized = decodedPath.replace(/^\/+/, "");
  if (!normalized.startsWith(`${targetUid}/`)) {
    return null;
  }
  return normalized;
}

async function listAllUserStoragePaths(
  adminClient: ReturnType<typeof createClient>,
  targetUid: string
): Promise<{ paths: string[]; error?: string }> {
  if (!targetUid) return { paths: [] };
  const collected: string[] = [];
  let offset = 0;
  const limit = 1000;
  while (true) {
    const { data, error } = await adminClient.storage.from(BUCKET).list(targetUid, {
      limit,
      offset,
    });
    if (error) {
      return { paths: collected, error: error.message };
    }
    const items = data ?? [];
    for (const item of items) {
      if (item?.name) {
        collected.push(`${targetUid}/${item.name}`);
      }
    }
    if (items.length < limit) break;
    offset += limit;
  }
  return { paths: collected };
}

async function getGoogleAccessToken(serviceAccount: {
  client_email: string;
  private_key: string;
}): Promise<string> {
  if (!serviceAccount?.client_email || !serviceAccount?.private_key) {
    throw new Error("FIREBASE_SERVICE_ACCOUNT_JSON غير صالح أو ينقصه client_email/private_key");
  }
  const privateKey = await importPKCS8(serviceAccount.private_key, "RS256");
  const assertion = await new SignJWT({
    scope: [
      "https://www.googleapis.com/auth/identitytoolkit",
      "https://www.googleapis.com/auth/datastore",
    ].join(" "),
  })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(serviceAccount.client_email)
    .setSubject(serviceAccount.client_email)
    .setAudience("https://oauth2.googleapis.com/token")
    .setIssuedAt()
    .setExpirationTime("5m")
    .sign(privateKey);

  const res = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  if (!res.ok) {
    const body = await res.text();
    throw new Error(`Google OAuth token failed (${res.status}): ${body}`);
  }
  const json = await res.json();
  return json.access_token as string;
}

async function lookupFirebaseAuthUser(
  accessToken: string,
  firebaseUid: string
): Promise<{ exists: boolean; error?: string }> {
  const res = await fetch(
    `https://identitytoolkit.googleapis.com/v1/projects/${FIREBASE_PROJECT_ID}/accounts:lookup`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ localId: [firebaseUid] }),
    }
  );
  if (!res.ok) {
    return { exists: false, error: `Firebase Auth lookup HTTP ${res.status}: ${await res.text()}` };
  }
  const json = await res.json();
  return { exists: Array.isArray(json?.users) && json.users.length > 0 };
}

async function deleteFirebaseAuthUser(
  accessToken: string,
  firebaseUid: string
): Promise<{ deleted: boolean; alreadyAbsent?: boolean; error?: string }> {
  const res = await fetch(
    `https://identitytoolkit.googleapis.com/v1/projects/${FIREBASE_PROJECT_ID}/accounts:delete`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ localId: firebaseUid }),
    }
  );
  if (res.ok) {
    return { deleted: true };
  }
  const text = await res.text();
  if (text.includes("USER_NOT_FOUND")) {
    return { deleted: true, alreadyAbsent: true };
  }
  return { deleted: false, error: `Firebase Auth delete HTTP ${res.status}: ${text}` };
}

function firestoreDocBaseUrl(): string {
  return `https://firestore.googleapis.com/v1/projects/${FIREBASE_PROJECT_ID}/databases/${FIRESTORE_DATABASE_ID}/documents`;
}

async function getFirestoreUserDocSnapshot(
  accessToken: string,
  firebaseUid: string
): Promise<{ snapshot: FirestoreDocumentSnapshot | null; error?: string }> {
  const res = await fetch(`${firestoreDocBaseUrl()}/users/${encodeURIComponent(firebaseUid)}`, {
    method: "GET",
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (res.status === 404) return { snapshot: null };
  if (!res.ok) return { snapshot: null, error: `Firestore GET HTTP ${res.status}: ${await res.text()}` };
  const doc = await res.json();
  return {
    snapshot: {
      name: doc.name,
      fields: doc.fields ?? {},
    },
  };
}

async function listUserChatMessageDocSnapshots(
  accessToken: string,
  firebaseUid: string
): Promise<{ docs: FirestoreDocumentSnapshot[]; error?: string }> {
  const res = await fetch(`${firestoreDocBaseUrl()}:runQuery`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      structuredQuery: {
        from: [{ collectionId: "chat_messages" }],
        where: {
          fieldFilter: {
            field: { fieldPath: "participants" },
            op: "ARRAY_CONTAINS",
            value: { stringValue: firebaseUid },
          },
        },
      },
    }),
  });
  if (!res.ok) {
    return { docs: [], error: `Firestore chat_messages query HTTP ${res.status}: ${await res.text()}` };
  }
  const rows = await res.json();
  const docs: FirestoreDocumentSnapshot[] = [];
  if (Array.isArray(rows)) {
    for (const row of rows) {
      if (typeof row?.document?.name === "string") {
        docs.push({
          name: row.document.name,
          fields: row.document.fields ?? {},
        });
      }
    }
  }
  return { docs };
}

async function deleteFirestoreUserDoc(
  accessToken: string,
  firebaseUid: string
): Promise<{ ok: boolean; detail: string; error?: string }> {
  const res = await fetch(`${firestoreDocBaseUrl()}/users/${encodeURIComponent(firebaseUid)}`, {
    method: "DELETE",
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (res.status === 404) {
    return { ok: true, detail: "Firestore user doc already absent" };
  }
  if (!res.ok) {
    const errText = await res.text();
    return { ok: false, detail: "Failed deleting Firestore user doc", error: `Firestore DELETE HTTP ${res.status}: ${errText}` };
  }
  return { ok: true, detail: "Firestore users/{uid} deleted" };
}

async function deleteFirestoreChatMessages(
  accessToken: string,
  docNames: string[]
): Promise<{ deletedCount: number; error?: string }> {
  let deletedCount = 0;
  for (let i = 0; i < docNames.length; i += 400) {
    const chunk = docNames.slice(i, i + 400);
    const res = await fetch(`${firestoreDocBaseUrl()}:batchWrite`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        writes: chunk.map((name) => ({ delete: name })),
      }),
    });
    if (!res.ok) {
      return {
        deletedCount,
        error: `Firestore batchWrite HTTP ${res.status}: ${await res.text()}`,
      };
    }
    const jsonRes = await res.json().catch(() => ({}));
    if (jsonRes?.status && typeof jsonRes.status.code === "number" && jsonRes.status.code !== 0) {
      return {
        deletedCount,
        error: `Firestore batchWrite status error (${jsonRes.status.code}): ${jsonRes.status.message ?? "unknown"}`,
      };
    }
    deletedCount += chunk.length;
  }
  return { deletedCount };
}

async function restoreFirestoreSnapshots(
  accessToken: string,
  userDoc: FirestoreDocumentSnapshot | null,
  chatDocs: FirestoreDocumentSnapshot[]
): Promise<string[]> {
  const rollbackErrors: string[] = [];
  const allDocs: FirestoreDocumentSnapshot[] = [];
  if (userDoc) allDocs.push(userDoc);
  allDocs.push(...chatDocs);
  for (let i = 0; i < allDocs.length; i += 400) {
    const chunk = allDocs.slice(i, i + 400);
    const res = await fetch(`${firestoreDocBaseUrl()}:batchWrite`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        writes: chunk.map((doc) => ({
          update: {
            name: doc.name,
            fields: doc.fields ?? {},
          },
        })),
      }),
    });
    if (!res.ok) {
      rollbackErrors.push(`firestore_rollback HTTP ${res.status}: ${await res.text()}`);
    } else {
      const jsonRes = await res.json().catch(() => ({}));
      if (jsonRes?.status && typeof jsonRes.status.code === "number" && jsonRes.status.code !== 0) {
        rollbackErrors.push(`firestore_rollback status error (${jsonRes.status.code}): ${jsonRes.status.message ?? "unknown"}`);
      }
    }
  }
  return rollbackErrors;
}

function dedupeByKey<T extends Record<string, unknown>>(rows: T[], key: string): T[] {
  const seen = new Set<string>();
  const out: T[] = [];
  for (const r of rows) {
    const k = String(r[key] ?? "");
    if (!k || !seen.has(k)) {
      if (k) seen.add(k);
      out.push(r);
    }
  }
  return out;
}

async function capturePostgresSnapshot(
  adminClient: ReturnType<typeof createClient>,
  targetFirebaseUid: string,
  targetProfileId: string,
  targetEmail: string
): Promise<{ snapshot: PostgresSnapshot; errors: string[] }> {
  const errors: string[] = [];
  let profileRows: Record<string, unknown>[] = [];
  let staffRows: Record<string, unknown>[] = [];
  let adsRows: Record<string, unknown>[] = [];
  let statusRows: Record<string, unknown>[] = [];
  let statusViewRows: Record<string, unknown>[] = [];
  let supportRows: Record<string, unknown>[] = [];

  if (targetProfileId || targetFirebaseUid) {
    const q = targetProfileId
      ? adminClient.from("profiles").select("*").eq("id", targetProfileId)
      : adminClient.from("profiles").select("*").eq("firebase_uid", targetFirebaseUid);
    const { data, error } = await q;
    if (error) errors.push(`profiles_snapshot: ${error.message}`);
    else profileRows = data ?? [];
  }

  if (targetEmail && targetEmail !== PRIMARY_ADMIN_EMAIL) {
    const { data, error } = await adminClient
      .from("app_staff")
      .select("*")
      .eq("email", targetEmail);
    if (error) errors.push(`app_staff_snapshot: ${error.message}`);
    else staffRows = data ?? [];
  }

  const adsCollected: Record<string, unknown>[] = [];
  if (targetFirebaseUid) {
    const { data, error } = await adminClient
      .from("ads")
      .select("*")
      .eq("firebase_uid", targetFirebaseUid);
    if (error) errors.push(`ads_uid_snapshot: ${error.message}`);
    else adsCollected.push(...(data ?? []));
  }
  if (targetProfileId) {
    const { data, error } = await adminClient
      .from("ads")
      .select("*")
      .eq("user_id", targetProfileId);
    if (error) errors.push(`ads_profile_snapshot: ${error.message}`);
    else adsCollected.push(...(data ?? []));
  }
  adsRows = dedupeByKey(adsCollected, "id");

  if (targetFirebaseUid) {
    const { data: stData, error: stErr } = await adminClient
      .from("store_statuses")
      .select("*")
      .eq("firebase_uid", targetFirebaseUid);
    if (stErr) errors.push(`store_statuses_snapshot: ${stErr.message}`);
    else statusRows = stData ?? [];

    const viewsCollected: Record<string, unknown>[] = [];
    const { data: vByUser, error: vUserErr } = await adminClient
      .from("store_status_views")
      .select("*")
      .eq("viewer_key", targetFirebaseUid);
    if (vUserErr) errors.push(`store_status_views_viewer_snapshot: ${vUserErr.message}`);
    else viewsCollected.push(...(vByUser ?? []));

    const statusIds = statusRows.map((s) => String(s.id ?? "")).filter(Boolean);
    if (statusIds.length > 0) {
      const { data: vByStatus, error: vStatusErr } = await adminClient
        .from("store_status_views")
        .select("*")
        .in("status_id", statusIds);
      if (vStatusErr) errors.push(`store_status_views_status_snapshot: ${vStatusErr.message}`);
      else viewsCollected.push(...(vByStatus ?? []));
    }
    const viewSeen = new Set<string>();
    for (const v of viewsCollected) {
      const composite = `${String(v.status_id ?? "")}:${String(v.viewer_key ?? "")}`;
      if (!viewSeen.has(composite)) {
        viewSeen.add(composite);
        statusViewRows.push(v);
      }
    }

    const { data: supData, error: supErr } = await adminClient
      .from("contact_messages")
      .select("*")
      .eq("firebase_uid", targetFirebaseUid);
    if (supErr) errors.push(`contact_messages_snapshot: ${supErr.message}`);
    else supportRows = supData ?? [];
  }

  return {
    snapshot: {
      profileRows,
      staffRows,
      adsRows,
      statusRows,
      statusViewRows,
      supportRows,
    },
    errors,
  };
}

async function restorePostgresSnapshots(
  adminClient: ReturnType<typeof createClient>,
  snap: PostgresSnapshot
): Promise<string[]> {
  const rollbackErrors: string[] = [];
  // Restore parents before children
  if (snap.profileRows.length > 0) {
    const { error } = await adminClient.from("profiles").upsert(snap.profileRows, { onConflict: "id" });
    if (error) rollbackErrors.push(`rollback_profiles: ${error.message}`);
  }
  if (snap.staffRows.length > 0) {
    const { error } = await adminClient.from("app_staff").upsert(snap.staffRows, { onConflict: "email" });
    if (error) rollbackErrors.push(`rollback_app_staff: ${error.message}`);
  }
  if (snap.adsRows.length > 0) {
    const { error } = await adminClient.from("ads").upsert(snap.adsRows, { onConflict: "id" });
    if (error) rollbackErrors.push(`rollback_ads: ${error.message}`);
  }
  if (snap.statusRows.length > 0) {
    const { error } = await adminClient.from("store_statuses").upsert(snap.statusRows, { onConflict: "id" });
    if (error) rollbackErrors.push(`rollback_store_statuses: ${error.message}`);
  }
  if (snap.statusViewRows.length > 0) {
    const { error } = await adminClient
      .from("store_status_views")
      .upsert(snap.statusViewRows, { onConflict: "status_id,viewer_key" });
    if (error) rollbackErrors.push(`rollback_store_status_views: ${error.message}`);
  }
  if (snap.supportRows.length > 0) {
    const { error } = await adminClient.from("contact_messages").upsert(snap.supportRows, { onConflict: "id" });
    if (error) rollbackErrors.push(`rollback_contact_messages: ${error.message}`);
  }
  return rollbackErrors;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (req.method !== "POST") {
    return jsonResponse({ ok: false, error: "Method not allowed" }, 405);
  }

  const steps: StepResult[] = [];
  const errors: string[] = [];

  try {
    const authHeader = req.headers.get("Authorization") ?? "";
    const bearer = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
    if (!bearer) {
      return jsonResponse({ ok: false, error: "Missing authorization bearer token" }, 401);
    }

    const { payload } = await jwtVerify(bearer, FIREBASE_JWKS, {
      issuer: `https://securetoken.google.com/${FIREBASE_PROJECT_ID}`,
      audience: FIREBASE_PROJECT_ID,
    });

    const callerUid = String(payload.sub ?? "").trim();
    const callerEmail = String(payload.email ?? "").trim().toLowerCase();
    const emailVerified = Boolean(payload.email_verified);
    if (!callerUid || !callerEmail || !emailVerified) {
      return jsonResponse({ ok: false, error: "Verified admin email required" }, 403);
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
    if (!supabaseUrl || !serviceRoleKey) {
      return jsonResponse({ ok: false, error: "Server configuration incomplete" }, 500);
    }

    const adminClient = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    const { data: staffRow, error: staffError } = await adminClient
      .from("app_staff")
      .select("role, active")
      .eq("email", callerEmail)
      .maybeSingle();

    const isAdmin =
      callerEmail === PRIMARY_ADMIN_EMAIL ||
      (!staffError && staffRow?.active === true && staffRow?.role === "admin");

    if (!isAdmin) {
      return jsonResponse({ ok: false, error: "هذه الصلاحية متاحة للأدمن العام فقط" }, 403);
    }

    const body = await req.json();
    const dryRun = Boolean(body?.dryRun);
    let targetFirebaseUid = String(body?.firebaseUid ?? "").trim();
    let targetProfileId = String(body?.profileId ?? "").trim();
    let targetEmail = String(body?.email ?? "").trim().toLowerCase();

    if (!targetFirebaseUid && !targetProfileId) {
      return jsonResponse({ ok: false, error: "معرف المستخدم غير صالح" }, 400);
    }

    // Resolve full target identifiers from profiles and strictly verify matching
    let profileQuery = adminClient
      .from("profiles")
      .select("id, firebase_uid, email, full_name, is_deleted");
    profileQuery = targetProfileId
      ? profileQuery.eq("id", targetProfileId)
      : profileQuery.eq("firebase_uid", targetFirebaseUid);
    const { data: resolvedProfile, error: profileLookupError } = await profileQuery.maybeSingle();
    if (profileLookupError) {
      return jsonResponse({ ok: false, error: `تعذر قراءة سجل المستخدم: ${profileLookupError.message}` }, 500);
    }
    if (resolvedProfile) {
      const dbId = String(resolvedProfile.id ?? "").trim();
      const dbUid = String(resolvedProfile.firebase_uid ?? "").trim();
      const dbEmail = String(resolvedProfile.email ?? "").trim().toLowerCase();

      if (targetProfileId && targetProfileId !== dbId) {
        return jsonResponse({ ok: false, error: "عدم تطابق معرف الملف الشخصي (Profile ID) مع سجل القاعدة" }, 400);
      }
      if (targetFirebaseUid && dbUid && targetFirebaseUid !== dbUid) {
        return jsonResponse({ ok: false, error: "عدم تطابق معرف Firebase UID مع سجل القاعدة" }, 400);
      }
      if (targetEmail && dbEmail && targetEmail !== dbEmail) {
        return jsonResponse({ ok: false, error: "عدم تطابق البريد الإلكتروني مع سجل القاعدة" }, 400);
      }

      if (!targetProfileId && dbId) targetProfileId = dbId;
      if (!targetFirebaseUid && dbUid) targetFirebaseUid = dbUid;
      if (!targetEmail && dbEmail) targetEmail = dbEmail;
    } else {
      return jsonResponse({ ok: false, error: "لم يتم العثور على سجل المستخدم في قاعدة البيانات (Profile not found)" }, 404);
    }

    if (
      targetEmail === PRIMARY_ADMIN_EMAIL ||
      (targetFirebaseUid && targetFirebaseUid === callerUid) ||
      (targetEmail && targetEmail === callerEmail)
    ) {
      return jsonResponse({ ok: false, error: "لا يمكن حذف حساب الأدمن الأساسي أو حسابك الحالي" }, 400);
    }

    // PHASE 0 (PREFLIGHT - ZERO MUTATIONS): capture complete snapshots & collect Storage paths
    const { snapshot: pgSnapshot, errors: snapErrors } = await capturePostgresSnapshot(
      adminClient,
      targetFirebaseUid,
      targetProfileId,
      targetEmail,
    );
    errors.push(...snapErrors);

    const storagePaths = new Set<string>();
    if (targetFirebaseUid) {
      for (const ad of pgSnapshot.adsRows) {
        if (typeof ad.image_url === "string") {
          const p = extractScopedUserStoragePath(ad.image_url, targetFirebaseUid);
          if (p) storagePaths.add(p);
        }
        if (Array.isArray(ad.image_urls)) {
          for (const u of ad.image_urls) {
            if (typeof u === "string") {
              const p = extractScopedUserStoragePath(u, targetFirebaseUid);
              if (p) storagePaths.add(p);
            }
          }
        }
      }
      for (const st of pgSnapshot.statusRows) {
        if (typeof st.image_url === "string") {
          const p = extractScopedUserStoragePath(st.image_url, targetFirebaseUid);
          if (p) storagePaths.add(p);
        }
      }
      const folderList = await listAllUserStoragePaths(adminClient, targetFirebaseUid);
      if (folderList.error) {
        errors.push(`storage_list: ${folderList.error}`);
      }
      for (const p of folderList.paths) {
        if (p.startsWith(`${targetFirebaseUid}/`)) {
          storagePaths.add(p);
        }
      }
    }

    const rawServiceAccount = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON") ?? "";
    const firebaseAdminConfigured = rawServiceAccount.trim().length > 0;

    // DRY RUN MODE: return complete audit plan without mutating anything
    if (dryRun) {
      let firebaseAuthAccountExists: boolean | null = null;
      let firestoreUserExists: boolean | null = null;
      let firestoreChatMessagesCount: number | null = null;

      if (firebaseAdminConfigured && targetFirebaseUid) {
        try {
          const serviceAccount = JSON.parse(rawServiceAccount);
          const accessToken = await getGoogleAccessToken(serviceAccount);
          const lookup = await lookupFirebaseAuthUser(accessToken, targetFirebaseUid);
          if (lookup.error) errors.push(lookup.error);
          firebaseAuthAccountExists = lookup.exists;

          const fsUser = await getFirestoreUserDocSnapshot(accessToken, targetFirebaseUid);
          if (fsUser.error) errors.push(fsUser.error);
          firestoreUserExists = fsUser.snapshot !== null;

          const chats = await listUserChatMessageDocSnapshots(accessToken, targetFirebaseUid);
          if (chats.error) errors.push(chats.error);
          firestoreChatMessagesCount = chats.docs.length;
        } catch (err) {
          errors.push(`firebase_admin_inspect: ${err instanceof Error ? err.message : String(err)}`);
        }
      }

      steps.push(
        { step: "ads", status: "planned", count: pgSnapshot.adsRows.length },
        { step: "store_statuses", status: "planned", count: pgSnapshot.statusRows.length },
        { step: "store_status_views", status: "planned", count: pgSnapshot.statusViewRows.length },
        { step: "contact_messages", status: "planned", count: pgSnapshot.supportRows.length },
        { step: "storage_objects", status: "planned", count: storagePaths.size },
        {
          step: "firebase_auth",
          status: firebaseAdminConfigured ? "planned" : "skipped",
          detail: firebaseAdminConfigured
            ? `accountExists=${String(firebaseAuthAccountExists)}`
            : "FIREBASE_SERVICE_ACCOUNT_JSON not configured",
        },
        {
          step: "firestore_user_and_chats",
          status: firebaseAdminConfigured ? "planned" : "skipped",
          count: firestoreChatMessagesCount ?? undefined,
          detail: firebaseAdminConfigured
            ? `userDocExists=${String(firestoreUserExists)}`
            : "FIREBASE_SERVICE_ACCOUNT_JSON not configured",
        },
      );

      return jsonResponse({
        ok: errors.length === 0,
        dryRun: true,
        target: {
          firebaseUid: targetFirebaseUid || null,
          profileId: targetProfileId || null,
          email: targetEmail || null,
          profileExists: Boolean(resolvedProfile),
        },
        wouldDelete: {
          adsCount: pgSnapshot.adsRows.length,
          statusesCount: pgSnapshot.statusRows.length,
          statusViewsCount: pgSnapshot.statusViewRows.length,
          supportMessagesCount: pgSnapshot.supportRows.length,
          storagePathsCount: storagePaths.size,
          firebaseAdminConfigured,
          firebaseAuthAccountExists,
          firestoreUserExists,
          firestoreChatMessagesCount,
        },
        steps,
        errors,
      }, errors.length === 0 ? 200 : 500);
    }

    // LIVE EXECUTION MODE: ABORT IMMEDIATELY WITH ZERO MUTATIONS IF PREFLIGHT IS INCOMPLETE
    if (errors.length > 0) {
      return jsonResponse(
        {
          ok: false,
          noDataLost: true,
          rolledBack: false,
          firebaseAuthDeleted: false,
          firestoreUserDeleted: false,
          error: "فشل الفحص المسبق قبل بدء الحذف؛ لم يتم حذف أي بيانات",
          steps,
          errors,
        },
        500,
      );
    }

    if (!firebaseAdminConfigured || !targetFirebaseUid) {
      const reason = !firebaseAdminConfigured
        ? "لم يتم تهيئة FIREBASE_SERVICE_ACCOUNT_JSON على الخادم؛ تم إيقاف الحذف لحماية البيانات من الفقدان الجزئي"
        : "معرف Firebase UID مفقود لهذا الحساب؛ تم إيقاف الحذف لحماية البيانات";
      steps.push({ step: "preflight_firebase_admin", status: "failed", detail: reason });
      return jsonResponse(
        {
          ok: false,
          noDataLost: true,
          rolledBack: false,
          firebaseAuthDeleted: false,
          firestoreUserDeleted: false,
          firebaseAuthError: reason,
          error: reason,
          steps,
          errors: [reason],
        },
        500,
      );
    }

    // Preflight Firebase Admin OAuth + snapshots BEFORE mutating Postgres or Storage
    let googleAccessToken = "";
    let firestoreUserSnap: FirestoreDocumentSnapshot | null = null;
    let firestoreChatSnaps: FirestoreDocumentSnapshot[] = [];
    try {
      const serviceAccount = JSON.parse(rawServiceAccount);
      googleAccessToken = await getGoogleAccessToken(serviceAccount);

      const authLookup = await lookupFirebaseAuthUser(googleAccessToken, targetFirebaseUid);
      if (authLookup.error) {
        throw new Error(authLookup.error);
      }
      const fsUserRes = await getFirestoreUserDocSnapshot(googleAccessToken, targetFirebaseUid);
      if (fsUserRes.error) {
        throw new Error(fsUserRes.error);
      }
      firestoreUserSnap = fsUserRes.snapshot;

      const fsChatsRes = await listUserChatMessageDocSnapshots(googleAccessToken, targetFirebaseUid);
      if (fsChatsRes.error) {
        throw new Error(fsChatsRes.error);
      }
      firestoreChatSnaps = fsChatsRes.docs;

      steps.push({
        step: "preflight_snapshots",
        status: "completed",
        detail: `Captured PG + Firestore snapshots (chats=${firestoreChatSnaps.length}, storage=${storagePaths.size})`,
      });
    } catch (err) {
      const msg = err instanceof Error ? err.message : String(err);
      steps.push({ step: "preflight_snapshots", status: "failed", detail: msg });
      return jsonResponse(
        {
          ok: false,
          noDataLost: true,
          rolledBack: false,
          firebaseAuthDeleted: false,
          firestoreUserDeleted: false,
          firebaseAuthError: msg,
          error: `تعذر التحقق من حساب Firebase أو أخذ نسخة احتياطية قبل الحذف؛ لم يتم المساس بأي بيانات: ${msg}`,
          steps,
          errors: [msg],
        },
        500,
      );
    }

    // STEP 1: Atomic Postgres Purge via RPC (single DB transaction) with rollback fallback
    let postgresPurged = false;
    const { data: rpcResult, error: rpcError } = await adminClient.rpc("admin_purge_user_supabase", {
      p_firebase_uid: targetFirebaseUid || null,
      p_profile_id: targetProfileId || null,
      p_email: targetEmail || null,
    });

    if (!rpcError) {
      postgresPurged = true;
      steps.push({
        step: "atomic_postgres_purge",
        status: "completed",
        detail: JSON.stringify(rpcResult ?? {}),
      });
    } else {
      const rpcMissing =
        rpcError.message.includes("admin_purge_user_supabase") ||
        rpcError.code === "PGRST202" ||
        rpcError.code === "42883";
      if (!rpcMissing) {
        // Atomic RPC failed inside DB -> Postgres already rolled back the whole transaction!
        steps.push({ step: "atomic_postgres_purge", status: "failed", detail: rpcError.message });
        return jsonResponse(
          {
            ok: false,
            noDataLost: true,
            rolledBack: true,
            firebaseAuthDeleted: false,
            firestoreUserDeleted: false,
            error: `فشل حذف سجلات قاعدة البيانات وتراجعت القاعدة تلقائياً دون فقدان أي بيانات: ${rpcError.message}`,
            steps,
            errors: [`atomic_postgres_purge: ${rpcError.message}`],
          },
          500,
        );
      }

      // Sequential fallback ONLY if RPC isn't created yet -> immediately restore PG snapshot on any table failure
      const seqErrors: string[] = [];
      if (targetFirebaseUid) {
        const statusIds = pgSnapshot.statusRows.map((s) => String(s.id ?? "")).filter(Boolean);
        if (statusIds.length > 0) {
          const { error: vStatusErr } = await adminClient
            .from("store_status_views")
            .delete()
            .in("status_id", statusIds);
          if (vStatusErr) seqErrors.push(`store_status_views_by_status: ${vStatusErr.message}`);
        }
        if (seqErrors.length === 0) {
          const { error: vErr } = await adminClient
            .from("store_status_views")
            .delete()
            .eq("viewer_key", targetFirebaseUid);
          if (vErr) seqErrors.push(`store_status_views: ${vErr.message}`);
        }
        if (seqErrors.length === 0) {
          const { error: stErr } = await adminClient
            .from("store_statuses")
            .delete()
            .eq("firebase_uid", targetFirebaseUid);
          if (stErr) seqErrors.push(`store_statuses: ${stErr.message}`);
        }
        if (seqErrors.length === 0) {
          const { error: supErr } = await adminClient
            .from("contact_messages")
            .delete()
            .eq("firebase_uid", targetFirebaseUid);
          if (supErr) seqErrors.push(`contact_messages: ${supErr.message}`);
        }
        if (seqErrors.length === 0) {
          const { error: adsUidErr } = await adminClient
            .from("ads")
            .delete()
            .eq("firebase_uid", targetFirebaseUid);
          if (adsUidErr) seqErrors.push(`ads_by_uid: ${adsUidErr.message}`);
        }
      }
      if (seqErrors.length === 0 && targetProfileId) {
        const { error: adsProfErr } = await adminClient
          .from("ads")
          .delete()
          .eq("user_id", targetProfileId);
        if (adsProfErr) seqErrors.push(`ads_by_profile: ${adsProfErr.message}`);
      }
      if (seqErrors.length === 0 && targetEmail && targetEmail !== PRIMARY_ADMIN_EMAIL) {
        const { error: staffDelErr } = await adminClient
          .from("app_staff")
          .delete()
          .eq("email", targetEmail);
        if (staffDelErr) seqErrors.push(`app_staff: ${staffDelErr.message}`);
      }
      if (seqErrors.length === 0 && (targetProfileId || targetFirebaseUid)) {
        const pq = targetProfileId
          ? adminClient.from("profiles").delete().eq("id", targetProfileId)
          : adminClient.from("profiles").delete().eq("firebase_uid", targetFirebaseUid);
        const { error: profErr } = await pq;
        if (profErr) seqErrors.push(`profiles: ${profErr.message}`);
      }

      if (seqErrors.length > 0) {
        const pgRbErrors = await restorePostgresSnapshots(adminClient, pgSnapshot);
        steps.push({
          step: "postgres_purge_fallback",
          status: pgRbErrors.length === 0 ? "rolled_back" : "failed",
          detail: [...seqErrors, ...pgRbErrors].join(" | "),
        });
        return jsonResponse(
          {
            ok: false,
            noDataLost: pgRbErrors.length === 0,
            rolledBack: pgRbErrors.length === 0,
            firebaseAuthDeleted: false,
            firestoreUserDeleted: false,
            error: "تعذر إكمال حذف سجلات Supabase وتمت استعادة السجلات دون فقدان البيانات",
            steps,
            errors: [...seqErrors, ...pgRbErrors],
          },
          500,
        );
      }
      postgresPurged = true;
      steps.push({ step: "postgres_purge_fallback", status: "completed" });
    }

    // STEP 2: Firestore Purge (users/{uid} + chat_messages). On ANY failure, restore Firestore + Postgres!
    let deletedUserDoc = false;
    let deletedChatDocs: FirestoreDocumentSnapshot[] = [];
    if (firestoreUserSnap) {
      const fsUserDel = await deleteFirestoreUserDoc(googleAccessToken, targetFirebaseUid);
      if (!fsUserDel.ok) {
        const pgRbErrors = await restorePostgresSnapshots(adminClient, pgSnapshot);
        steps.push({ step: "delete_firestore_user", status: "failed", detail: fsUserDel.error });
        return jsonResponse(
          {
            ok: false,
            noDataLost: pgRbErrors.length === 0,
            rolledBack: pgRbErrors.length === 0,
            firebaseAuthDeleted: false,
            firestoreUserDeleted: false,
            error: "فشل حذف مستند المستخدم في Firestore وتمت استعادة جميع سجلات Supabase دون فقدان البيانات",
            steps,
            errors: [fsUserDel.error ?? fsUserDel.detail, ...pgRbErrors],
          },
          500,
        );
      }
      deletedUserDoc = true;
      steps.push({ step: "delete_firestore_user", status: "completed", detail: fsUserDel.detail });
    } else {
      steps.push({ step: "delete_firestore_user", status: "skipped", detail: "Firestore user doc absent" });
    }

    if (firestoreChatSnaps.length > 0) {
      const chatDel = await deleteFirestoreChatMessages(
        googleAccessToken,
        firestoreChatSnaps.map((d) => d.name),
      );
      if (chatDel.error) {
        deletedChatDocs = firestoreChatSnaps.slice(0, chatDel.deletedCount);
        const fsRbErrors = await restoreFirestoreSnapshots(
          googleAccessToken,
          deletedUserDoc ? firestoreUserSnap : null,
          deletedChatDocs,
        );
        const pgRbErrors = postgresPurged ? await restorePostgresSnapshots(adminClient, pgSnapshot) : [];
        steps.push({
          step: "delete_firestore_chats",
          status: fsRbErrors.length === 0 && pgRbErrors.length === 0 ? "rolled_back" : "failed",
          detail: chatDel.error,
        });
        return jsonResponse(
          {
            ok: false,
            noDataLost: fsRbErrors.length === 0 && pgRbErrors.length === 0,
            rolledBack: fsRbErrors.length === 0 && pgRbErrors.length === 0,
            firebaseAuthDeleted: false,
            firestoreUserDeleted: false,
            error: "فشل حذف رسائل الدردشة في Firestore وتمت استعادة جميع البيانات دون فقدان",
            steps,
            errors: [chatDel.error, ...fsRbErrors, ...pgRbErrors],
          },
          500,
        );
      }
      deletedChatDocs = firestoreChatSnaps;
      steps.push({ step: "delete_firestore_chats", status: "completed", count: chatDel.deletedCount });
    } else {
      steps.push({ step: "delete_firestore_chats", status: "skipped", count: 0 });
    }

    // STEP 3: Firebase Auth Delete. On failure, restore BOTH Firestore & Postgres snapshots!
    const authResult = await deleteFirebaseAuthUser(googleAccessToken, targetFirebaseUid);
    if (!authResult.deleted) {
      const fsRbErrors = await restoreFirestoreSnapshots(
        googleAccessToken,
        deletedUserDoc ? firestoreUserSnap : null,
        deletedChatDocs,
      );
      const pgRbErrors = postgresPurged ? await restorePostgresSnapshots(adminClient, pgSnapshot) : [];
      const allErrors = [
        `firebase_auth_delete: ${authResult.error ?? "unknown error"}`,
        ...fsRbErrors,
        ...pgRbErrors,
      ];
      steps.push({
        step: "delete_firebase_auth",
        status: fsRbErrors.length === 0 && pgRbErrors.length === 0 ? "rolled_back" : "failed",
        detail: authResult.error,
      });
      return jsonResponse(
        {
          ok: false,
          noDataLost: fsRbErrors.length === 0 && pgRbErrors.length === 0,
          rolledBack: fsRbErrors.length === 0 && pgRbErrors.length === 0,
          firebaseAuthDeleted: false,
          firestoreUserDeleted: false,
          firebaseAuthError: authResult.error ?? null,
          error: "فشل حذف حساب Firebase Auth وتم التراجع عن تغييرات قاعدة البيانات وFirestore دون فقدان البيانات",
          steps,
          errors: allErrors,
        },
        500,
      );
    }

    steps.push({
      step: "delete_firebase_auth",
      status: "completed",
      detail: authResult.alreadyAbsent ? "Already absent in Firebase Auth" : "Deleted from Firebase Auth",
    });

    // STEP 4: Storage Cleanup (${uid}/ only) AFTER Postgres + Firestore + Firebase Auth all succeeded!
    let storageFailed = false;
    let storageErrorMsg: string | null = null;
    if (storagePaths.size > 0) {
      const pathsArray = Array.from(storagePaths);
      const { error: storageRemoveErr } = await adminClient.storage.from(BUCKET).remove(pathsArray);
      if (storageRemoveErr) {
        storageFailed = true;
        storageErrorMsg = storageRemoveErr.message;
        errors.push(`storage_remove: ${storageRemoveErr.message}`);
        steps.push({
          step: "delete_storage_objects",
          status: "failed",
          count: pathsArray.length,
          detail: storageRemoveErr.message,
        });
      } else {
        steps.push({ step: "delete_storage_objects", status: "completed", count: pathsArray.length });
      }
    } else {
      steps.push({ step: "delete_storage_objects", status: "skipped", detail: "No user storage objects found" });
    }

    const fullyDeleted = errors.length === 0 && !storageFailed;
    return jsonResponse(
      {
        ok: fullyDeleted,
        partiallyCompleted: storageFailed,
        rolledBack: false,
        firebaseAuthDeleted: true,
        firestoreUserDeleted: true,
        softBlockedFallback: false,
        firebaseAuthError: null,
        storageError: storageErrorMsg,
        steps,
        errors,
      },
      fullyDeleted ? 200 : 207,
    );
  } catch (err) {
    const message = err instanceof Error ? err.message : String(err);
    errors.push(message);
    return jsonResponse(
      { ok: false, error: message, steps, errors },
      500,
    );
  }
});
