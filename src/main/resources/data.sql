-- Seed transactions for demo customer C001 (the fraud scenario from the diagram)
-- Customer is in Mumbai, but we'll see suspicious Vegas + ATM transactions

INSERT INTO transactions (id, customer_id, merchant, amount, country, city, transaction_date, category, is_flagged)
VALUES
  ('TXN001', 'C001', 'Taj Mahal Palace Restaurant', 12.50, 'IN', 'Mumbai', DATEADD(DAY, -1, NOW()), 'FOOD', false),
  ('TXN002', 'C001', 'Mumbai Metro', 0.80, 'IN', 'Mumbai', DATEADD(DAY, -1, NOW()), 'TRANSPORT', false),
  ('TXN003', 'C001', 'Amazon India', 45.00, 'IN', 'Mumbai', DATEADD(DAY, -2, NOW()), 'SHOPPING', false),
  ('TXN004', 'C001', 'Bellagio Casino Vegas', 4200.00, 'US', 'Las Vegas', DATEADD(HOUR, -3, NOW()), 'GAMBLING', false),
  ('TXN005', 'C001', 'ATM Withdrawal - Vegas Strip', 800.00, 'US', 'Las Vegas', DATEADD(HOUR, -5, NOW()), 'ATM', false),
  ('TXN006', 'C001', 'ATM Withdrawal - McCarran Airport', 500.00, 'US', 'Las Vegas', DATEADD(HOUR, -6, NOW()), 'ATM', false),
  ('TXN007', 'C001', 'Swiggy Food Delivery', 8.00, 'IN', 'Mumbai', DATEADD(DAY, -3, NOW()), 'FOOD', false),
  ('TXN008', 'C001', 'Netflix India', 15.00, 'IN', 'Mumbai', DATEADD(DAY, -5, NOW()), 'SUBSCRIPTION', false);

-- Seed a clean customer for testing the non-fraud path
INSERT INTO transactions (id, customer_id, merchant, amount, country, city, transaction_date, category, is_flagged)
VALUES
  ('TXN101', 'C002', 'Starbucks', 5.50, 'IN', 'Bangalore', DATEADD(DAY, -1, NOW()), 'FOOD', false),
  ('TXN102', 'C002', 'Uber', 12.00, 'IN', 'Bangalore', DATEADD(DAY, -1, NOW()), 'TRANSPORT', false),
  ('TXN103', 'C002', 'BigBasket', 30.00, 'IN', 'Bangalore', DATEADD(DAY, -2, NOW()), 'GROCERY', false),
  ('TXN104', 'C002', 'Zomato', 18.00, 'IN', 'Bangalore', DATEADD(DAY, -3, NOW()), 'FOOD', false);
