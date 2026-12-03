-- Nur für Tests: simuliert eine spätere Migration auf einer bestehenden Datenbank.
ALTER TABLE projects ADD COLUMN beschreibung TEXT;
UPDATE projects SET beschreibung = 'migriert';
