ALTER TABLE shops ADD COLUMN business_type text NOT NULL DEFAULT 'retail'
  CHECK (business_type IN ('retail','wholesale','mobile','auto_parts')),
  ADD COLUMN workspace_request_id text;
CREATE UNIQUE INDEX shops_workspace_creation ON shops(owner_user_id, workspace_request_id)
  WHERE workspace_request_id IS NOT NULL;
