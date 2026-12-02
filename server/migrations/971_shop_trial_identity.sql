-- Retain a pseudonymous trial claim across shop/account deletion.
CREATE TABLE shop_trial_salt (
  singleton boolean PRIMARY KEY CHECK (singleton),
  value uuid NOT NULL DEFAULT gen_random_uuid()
);
INSERT INTO shop_trial_salt(singleton) VALUES (true);
CREATE TABLE shop_trial_claims (identity_key bytea PRIMARY KEY, started_at bigint NOT NULL);
CREATE FUNCTION shop_trial_key(address text) RETURNS bytea LANGUAGE sql STABLE STRICT AS $$
  WITH mailbox AS (SELECT lower(trim(address)) AS addr),
  normalized AS (
    SELECT CASE WHEN split_part(addr,'@',2) IN ('gmail.com','googlemail.com')
      THEN replace(split_part(split_part(addr,'@',1),'+',1),'.','') || '@gmail.com'
      ELSE addr END AS addr FROM mailbox
  )
  SELECT sha256(convert_to(value::text || ':' || addr,'UTF8')) FROM normalized, shop_trial_salt
$$;
ALTER TABLE shops ADD COLUMN trial_started_at bigint, ADD COLUMN trial_identity_key bytea;
-- Install identifiers from authenticated sessions are retained only as salted hashes.
CREATE TABLE shop_trial_install (
  install_key bytea PRIMARY KEY,
  identity_key bytea NOT NULL
);
CREATE TABLE shop_trial_credit (
  identity_key bytea NOT NULL,
  doc_key bytea NOT NULL,
  terms_hash bytea NOT NULL,
  transaction_key bytea,
  PRIMARY KEY(identity_key,doc_key)
);
INSERT INTO shop_trial_claims(identity_key, started_at)
SELECT shop_trial_key(u.email), min(s.created_at) FROM shops s JOIN users u ON u.id=s.owner_user_id
WHERE nullif(trim(u.email),'') IS NOT NULL GROUP BY shop_trial_key(u.email);
-- Existing shops keep their original window. New ones use the first eligible account date.
CREATE FUNCTION set_shop_trial_start() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE owner_created bigint; mailbox_key bytea;
BEGIN
  SELECT created_at, shop_trial_key(nullif(trim(email),'')) INTO STRICT owner_created, mailbox_key
    FROM users WHERE id=NEW.owner_user_id;
  NEW.trial_started_at := least(owner_created,NEW.created_at);
  NEW.trial_identity_key := coalesce(mailbox_key, sha256(convert_to(NEW.owner_user_id,'UTF8')));
  IF mailbox_key IS NOT NULL THEN
    INSERT INTO shop_trial_claims(identity_key,started_at) VALUES (mailbox_key,NEW.trial_started_at)
      ON CONFLICT(identity_key) DO UPDATE SET started_at=least(shop_trial_claims.started_at, EXCLUDED.started_at)
      RETURNING started_at INTO NEW.trial_started_at;
  END IF;
  RETURN NEW;
END $$;
CREATE TRIGGER shops_trial_start BEFORE INSERT ON shops FOR EACH ROW EXECUTE FUNCTION set_shop_trial_start();
