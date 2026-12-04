DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = 'public' AND table_name = 'clients'
  ) THEN
    ALTER TABLE clients ADD COLUMN IF NOT EXISTS symbol_serial varchar(40);
    ALTER TABLE clients ADD COLUMN IF NOT EXISTS vote_line varchar(80);
    ALTER TABLE clients ADD COLUMN IF NOT EXISTS client_photo text;
    ALTER TABLE clients ADD COLUMN IF NOT EXISTS symbol_image text;
  END IF;
END $$;
