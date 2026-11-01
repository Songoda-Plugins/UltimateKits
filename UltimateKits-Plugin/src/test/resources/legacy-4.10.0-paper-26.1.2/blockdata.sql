-- Schema copied from UltimateKits 4.10.0 database migrations `_1_InitialMigration`.
CREATE TABLE ultimatekits_blockdata (
  type TEXT NOT NULL,
  kit TEXT NOT NULL,
  holograms BOOLEAN NOT NULL,
  displayItems BOOLEAN NOT NULL,
  particles BOOLEAN NOT NULL,
  itemOverride BOOLEAN NOT NULL,
  world TEXT NOT NULL,
  x INTEGER NOT NULL,
  y INTEGER NOT NULL,
  z INTEGER NOT NULL
);
INSERT INTO ultimatekits_blockdata
(type, kit, holograms, displayItems, particles, itemOverride, world, x, y, z)
VALUES ('CRATE', 'Tools', TRUE, FALSE, TRUE, TRUE, 'world', 16, 64, -3);
