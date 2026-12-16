# Production migration history warning

The live Supabase project already contains several migrations whose original SQL files are not present in this ZIP, and some older local files had version numbers that did not match the live migration history. To prevent an accidental `supabase db push`, unverified/unapplied SQL files were moved to `supabase/legacy-not-to-apply/`.

The active folder retains only local migrations whose version numbers match the live history and the new migrations verified as applied to production. This is **not yet a complete clean-install migration history**. Do not create a fresh production database or run a bulk migration push from this folder until the missing production migration SQL has been recovered and reconciled.

Production is the source of truth. For the current project, do not replay archived migrations. In particular, never run archived scripts that delete category frame settings or create a user-data purge function.


