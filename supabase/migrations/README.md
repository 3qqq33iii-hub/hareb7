# Production migration history warning

The live Supabase project already contains several migrations whose original SQL files are not present in this ZIP, and some older local files had version numbers that did not match the live migration history. To prevent an accidental `supabase db push`, unverified/unapplied SQL files were moved to `supabase/legacy-not-to-apply/`.

The active folder retains only local migrations whose version numbers match the live history and the new migrations verified as applied to production. This is **not yet a complete clean-install migration history**. Do not create a fresh production database or run a bulk migration push from this folder until the missing production migration SQL has been recovered and reconciled.

Production is the source of truth. For the current project, do not replay archived migrations. In particular, never run archived scripts that delete category frame settings or create a user-data purge function.




## Verified reconciliation status — 2026-12-17

- The connected production database reports **34 applied migration records**.
- The active `supabase/migrations` directory now contains only SQL filenames whose version prefixes match an applied production migration.
- **20 production migration records still have no recoverable, exact original SQL file in this repository.** The two files named `remote_sync_hotfix_1` and `remote_sync_hotfix_2` are placeholders only; they do not reproduce the original production schema changes.
- The unapplied local SQL files with mismatched version prefixes, including `20261216100000_staff_role_permissions.sql`, were preserved under `supabase/legacy-not-to-apply/` so Supabase CLI will not replay them from the active migration directory.
- The two newly applied production migrations are `20261216211753_harden_staff_profile_storage_permissions.sql` and `20261216211834_move_verified_badge_definer_to_private.sql`.
- This repository is **not a clean-install migration bundle**. Do not run `supabase db push` or use this migration directory to initialize a new production database until all 20 missing production SQL files have been recovered and reconciled.
