CREATE TABLE IF NOT EXISTS division_rolls (
  id bigserial PRIMARY KEY,
  place_key varchar(200) NOT NULL,
  state_name varchar(80),
  lok_sabha_name varchar(80),
  assembly_name varchar(80),
  mandal_name varchar(80),
  area_name varchar(80),
  area_kind varchar(20),
  area_code varchar(16),
  configured boolean NOT NULL DEFAULT false,
  source varchar(20),
  booths_json text,
  voters_json text,
  updated_at timestamp,
  CONSTRAINT division_rolls_place_key UNIQUE (place_key)
);
