-- Enforce that an ad's Firebase identity and profile owner remain the same
-- for client-side updates and deletes. Admin access remains governed by
-- ads_admin_full_access and is intentionally unchanged.

DROP POLICY IF EXISTS ads_update_firebase_owner ON public.ads;

CREATE POLICY ads_update_firebase_owner
ON public.ads
FOR UPDATE
TO anon, authenticated
USING (
  firebase_uid = (SELECT auth.jwt() ->> 'sub')
  AND (SELECT auth.jwt() ->> 'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
  AND (SELECT auth.jwt() ->> 'aud') = 'hareb77-2e2e0'
  AND EXISTS (
    SELECT 1
    FROM public.profiles AS p
    WHERE p.id = ads.user_id
      AND p.firebase_uid = (SELECT auth.jwt() ->> 'sub')
      AND COALESCE(p.is_deleted, false) = false
      AND COALESCE(p.is_restricted, false) = false
      AND COALESCE(p.restrict_posting, false) = false
  )
)
WITH CHECK (
  firebase_uid = (SELECT auth.jwt() ->> 'sub')
  AND (SELECT auth.jwt() ->> 'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
  AND (SELECT auth.jwt() ->> 'aud') = 'hareb77-2e2e0'
  AND EXISTS (
    SELECT 1
    FROM public.profiles AS p
    WHERE p.id = ads.user_id
      AND p.firebase_uid = (SELECT auth.jwt() ->> 'sub')
      AND COALESCE(p.is_deleted, false) = false
      AND COALESCE(p.is_restricted, false) = false
      AND COALESCE(p.restrict_posting, false) = false
  )
);

DROP POLICY IF EXISTS ads_delete_firebase_owner ON public.ads;

CREATE POLICY ads_delete_firebase_owner
ON public.ads
FOR DELETE
TO anon, authenticated
USING (
  firebase_uid = (SELECT auth.jwt() ->> 'sub')
  AND (SELECT auth.jwt() ->> 'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
  AND (SELECT auth.jwt() ->> 'aud') = 'hareb77-2e2e0'
  AND EXISTS (
    SELECT 1
    FROM public.profiles AS p
    WHERE p.id = ads.user_id
      AND p.firebase_uid = (SELECT auth.jwt() ->> 'sub')
      AND COALESCE(p.is_deleted, false) = false
  )
);
