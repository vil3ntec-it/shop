DO $$ BEGIN
  IF EXISTS (SELECT 1 FROM shops WHERE workspace_request_id IS NOT NULL) THEN
    RAISE EXCEPTION 'Cannot remove workspace identity while additional businesses exist';
  END IF;
END $$;
DROP INDEX shops_workspace_creation;
ALTER TABLE shops DROP COLUMN workspace_request_id, DROP COLUMN business_type;
DELETE FROM schema_migrations WHERE version = '972_business_workspaces.sql';
