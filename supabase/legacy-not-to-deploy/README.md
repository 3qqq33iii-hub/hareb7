# Supabase functions quarantined from deployment

This directory is intentionally outside `supabase/functions/` so Supabase CLI deployments do not discover these obsolete functions.

## delete-user-permanently

This is a historical, non-deployable source archive only. It references an old Firestore database and destructive Postgres/Storage cleanup paths that conflict with the current product rule: deleting a Firebase Auth account must preserve Supabase ads, messages, statuses, images, profiles, and settings.

- Do not copy this file back under `supabase/functions/`.
- Do not deploy it.
- Do not invoke it.
- The only supported user-management Edge Function is `admin-user-management`.
- The current app uses a soft-delete/lock on `public.profiles` and deletes only the Firebase Auth identity through the supported function.
