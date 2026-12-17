-- Refuse rollback while monthly history/settings exist. Keep those records intact.
ALTER TABLE owner_report_settings
  DROP CONSTRAINT owner_report_settings_frequency_check,
  ADD CONSTRAINT owner_report_settings_frequency_check CHECK (frequency IN ('daily','weekly'));
ALTER TABLE owner_reports
  DROP CONSTRAINT owner_reports_frequency_check,
  ADD CONSTRAINT owner_reports_frequency_check CHECK (frequency IN ('daily','weekly'));
