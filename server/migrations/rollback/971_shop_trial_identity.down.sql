DROP TABLE IF EXISTS shop_trial_install;
DROP TABLE IF EXISTS shop_trial_credit;
ALTER TABLE shops DROP COLUMN IF EXISTS trial_identity_key;
DROP TRIGGER IF EXISTS shops_trial_start ON shops;
DROP FUNCTION IF EXISTS set_shop_trial_start();
ALTER TABLE shops DROP COLUMN IF EXISTS trial_started_at;
DROP FUNCTION IF EXISTS shop_trial_key(text);
DROP TABLE IF EXISTS shop_trial_claims;
DROP TABLE IF EXISTS shop_trial_salt;
