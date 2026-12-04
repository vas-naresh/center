DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = 'public' AND table_name = 'clients'
  ) THEN
    ALTER TABLE clients ADD COLUMN IF NOT EXISTS admin_pin_hash varchar(80);
    ALTER TABLE clients ADD COLUMN IF NOT EXISTS pin_must_change boolean DEFAULT true;
    ALTER TABLE clients ADD COLUMN IF NOT EXISTS state_name varchar(80);
    ALTER TABLE clients ADD COLUMN IF NOT EXISTS lok_sabha_name varchar(80);
    UPDATE clients SET pin_must_change = true WHERE pin_must_change IS NULL;
    UPDATE clients SET state_name = 'Telangana' WHERE state_name IS NULL OR state_name = '';
  END IF;
END $$;

CREATE TABLE IF NOT EXISTS audit_logs (
  id bigserial PRIMARY KEY,
  client_id bigint,
  action varchar(40) NOT NULL,
  actor varchar(40),
  detail varchar(300),
  created_at timestamp with time zone NOT NULL
);

CREATE TABLE IF NOT EXISTS booth_records (
  id bigserial PRIMARY KEY,
  client_id bigint NOT NULL,
  booth_number varchar(20) NOT NULL,
  booth_name varchar(160) NOT NULL,
  status varchar(20) NOT NULL,
  deleted_at timestamp with time zone,
  updated_at timestamp with time zone NOT NULL,
  CONSTRAINT uq_booth_client_number UNIQUE (client_id, booth_number)
);
