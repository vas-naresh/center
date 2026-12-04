CREATE TABLE IF NOT EXISTS lok_sabhas (
  id bigserial PRIMARY KEY,
  name varchar(80) NOT NULL,
  code varchar(8) NOT NULL,
  CONSTRAINT lok_sabhas_name_key UNIQUE (name),
  CONSTRAINT lok_sabhas_code_key UNIQUE (code)
);
DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = 'public' AND table_name = 'constituencies'
  ) THEN
    ALTER TABLE constituencies ADD COLUMN IF NOT EXISTS lok_sabha_id bigint;
  END IF;
END $$;
