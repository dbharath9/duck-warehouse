-- Demo data, loaded only when classpath:db/demo is added to spring.flyway.locations
-- (docker-compose does this). Two Red/Large rows at different prices demonstrate
-- cheapest-first lot allocation in quotes.
INSERT INTO ducks (color, size, price, quantity) VALUES
  ('Red',    'XLarge', 200.00, 10000),
  ('Red',    'Large',   10.00,   400),
  ('Red',    'Large',   12.50,   900),
  ('Green',  'Medium',   8.75,   150),
  ('Yellow', 'Small',    3.20,  2500),
  ('Black',  'XSmall',   2.10,    50);
