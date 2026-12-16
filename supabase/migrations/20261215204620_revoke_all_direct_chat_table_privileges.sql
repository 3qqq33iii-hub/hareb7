-- Chat clients must call the guarded RPCs; remove all direct table privileges,
-- including TRUNCATE, REFERENCES and TRIGGER (not only SELECT/INSERT/UPDATE/DELETE).
revoke all on table public.chat_messages from public, anon, authenticated;


