-- Optional ad description field; existing ads remain valid and unchanged.
alter table public.ads
  add column if not exists description text
  check (description is null or length(description) <= 4000);


