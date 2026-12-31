-- A visitor without an account gets a temporary guest account when an admin allows guests to do more than watch
ALTER TABLE users ADD COLUMN guest BOOLEAN NOT NULL DEFAULT false;
