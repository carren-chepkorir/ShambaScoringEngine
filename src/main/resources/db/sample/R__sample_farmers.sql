-- ============================================================
-- SYNTHETIC sample farmers for local development and evaluation.
-- All names, phone numbers and loan histories are invented.
-- Loaded only with the 'dev' profile (see application-dev.properties).
-- Repeatable migration: re-runs whenever this file changes.
-- ============================================================

DELETE FROM farmers WHERE phone_number LIKE '+2547001000%';  -- events cascade

INSERT INTO farmers (phone_number, full_name, county) VALUES
    ('+254700100001', 'Grace Wanjiru', 'Nyeri'),
    ('+254700100002', 'Peter Kiptoo', 'Uasin Gishu'),
    ('+254700100003', 'Mary Nafula', 'Bungoma'),
    ('+254700100004', 'John Otieno', 'Kisumu'),
    ('+254700100005', 'Esther Chebet', 'Trans-Nzoia'),
    ('+254700100006', 'Samuel Mutua', 'Machakos'),
    ('+254700100007', 'Faith Akinyi', 'Kakamega'),
    ('+254700100008', 'David Kimani', 'Nakuru'),
    ('+254700100009', 'Lucy Moraa', 'Nyeri'),
    ('+254700100010', 'Joseph Wekesa', 'Bungoma'),
    ('+254700100011', 'Agnes Njeri', 'Meru'),
    ('+254700100012', 'Kevin Ochieng', 'Kisumu'),
    ('+254700100013', 'Ruth Jepkosgei', 'Uasin Gishu'),
    ('+254700100014', 'Daniel Barasa', 'Kakamega'),
    ('+254700100015', 'Joyce Kerubo', 'Narok'),
    ('+254700100016', 'Moses Kiprono', 'Trans-Nzoia'),
    ('+254700100017', 'Mercy Wambui', 'Nyeri'),
    ('+254700100018', 'Brian Kibet', 'Uasin Gishu'),
    ('+254700100019', 'Sarah Atieno', 'Kisumu'),
    ('+254700100020', 'Paul Muthoni', 'Meru'),
    ('+254700100021', 'Janet Nekesa', 'Bungoma'),
    ('+254700100022', 'Collins Koech', 'Nakuru'),
    ('+254700100023', 'Alice Mwende', 'Machakos'),
    ('+254700100024', 'Isaac Wafula', 'Kakamega'),
    ('+254700100025', 'Naomi Sankale', 'Narok');

INSERT INTO farming_events (farmer_id, event_type, event_data, recorded_at)
SELECT f.id, e.event_type, e.event_data::jsonb, e.recorded_at::timestamp
FROM (VALUES
    ('+254700100001', 'LOAN_REPAID', '{"amount_kes": 10000, "reason": "Seed and fertiliser"}', '2024-03-15'),
    ('+254700100001', 'LOAN_REPAID', '{"amount_kes": 15000, "reason": "Potato seed"}', '2024-10-20'),
    ('+254700100001', 'LOAN_REPAID', '{"amount_kes": 20000, "reason": "Inputs"}', '2025-04-10'),
    ('+254700100002', 'LOAN_REPAID', '{"amount_kes": 20000, "reason": "Maize inputs"}', '2024-04-01'),
    ('+254700100002', 'LOAN_REPAID', '{"amount_kes": 25000, "reason": "Maize inputs"}', '2025-03-28'),
    ('+254700100002', 'LOAN_REPAID', '{"amount_kes": 30000, "reason": "Harvest storage"}', '2025-10-15'),
    ('+254700100003', 'LOAN_REPAID', '{"amount_kes": 8000, "reason": "Seed"}', '2024-05-12'),
    ('+254700100003', 'LOAN_REPAID', '{"amount_kes": 12000, "reason": "Fertiliser"}', '2025-02-20'),
    ('+254700100004', 'LOAN_REPAID', '{"amount_kes": 10000, "reason": "Inputs"}', '2024-02-14'),
    ('+254700100004', 'LOAN_REPAID', '{"amount_kes": 10000, "reason": "Irrigation pump repair"}', '2024-09-30'),
    ('+254700100004', 'LOAN_REPAID', '{"amount_kes": 15000, "reason": "Inputs"}', '2025-05-05'),
    ('+254700100004', 'LOAN_REPAID', '{"amount_kes": 15000, "reason": "Inputs"}', '2025-11-01'),
    ('+254700100005', 'LOAN_REPAID', '{"amount_kes": 30000, "reason": "Maize inputs"}', '2024-03-10'),
    ('+254700100005', 'LOAN_REPAID', '{"amount_kes": 35000, "reason": "Maize inputs"}', '2025-03-12'),
    ('+254700100006', 'LOAN_REPAID', '{"amount_kes": 5000, "reason": "Seed"}', '2024-10-05'),
    ('+254700100006', 'LOAN_REPAID', '{"amount_kes": 8000, "reason": "Water tank"}', '2025-03-22'),
    ('+254700100007', 'LOAN_REPAID', '{"amount_kes": 10000, "reason": "Inputs"}', '2024-04-18'),
    ('+254700100007', 'LOAN_REPAID', '{"amount_kes": 12000, "reason": "Inputs"}', '2024-11-02'),
    ('+254700100007', 'LOAN_DEFAULTED', '{"amount_kes": 12000, "reason": "Crop failure after hailstorm"}', '2025-06-20'),
    ('+254700100007', 'LOAN_REPAID', '{"amount_kes": 10000, "reason": "Inputs"}', '2025-10-30'),
    ('+254700100008', 'LOAN_REPAID', '{"amount_kes": 20000, "reason": "Potato seed"}', '2024-03-01'),
    ('+254700100008', 'LOAN_DEFAULTED', '{"amount_kes": 25000, "reason": "Price collapse at harvest"}', '2024-12-15'),
    ('+254700100008', 'LOAN_REPAID', '{"amount_kes": 20000, "reason": "Inputs"}', '2025-04-02'),
    ('+254700100008', 'LOAN_REPAID', '{"amount_kes": 20000, "reason": "Inputs"}', '2025-09-18'),
    ('+254700100009', 'LOAN_REPAID', '{"amount_kes": 15000, "reason": "Inputs"}', '2024-05-20'),
    ('+254700100009', 'LOAN_REPAID', '{"amount_kes": 15000, "reason": "Inputs"}', '2025-01-25'),
    ('+254700100009', 'LOAN_DEFAULTED', '{"amount_kes": 15000, "reason": "Medical emergency in family"}', '2025-07-14'),
    ('+254700100009', 'LOAN_REPAID', '{"amount_kes": 12000, "reason": "Inputs"}', '2025-11-20'),
    ('+254700100010', 'LOAN_REPAID', '{"amount_kes": 10000, "reason": "Inputs"}', '2024-04-09'),
    ('+254700100010', 'LOAN_REPAID', '{"amount_kes": 10000, "reason": "Inputs"}', '2024-10-11'),
    ('+254700100010', 'LOAN_REPAID', '{"amount_kes": 15000, "reason": "Inputs"}', '2025-04-15'),
    ('+254700100010', 'LOAN_DEFAULTED', '{"amount_kes": 15000, "reason": "Late repayment, written off"}', '2025-10-28'),
    ('+254700100011', 'LOAN_REPAID', '{"amount_kes": 10000, "reason": "Inputs"}', '2024-06-01'),
    ('+254700100011', 'LOAN_DEFAULTED', '{"amount_kes": 12000, "reason": "Drought losses"}', '2025-02-10'),
    ('+254700100012', 'LOAN_DEFAULTED', '{"amount_kes": 10000, "reason": "Not specified"}', '2024-07-07'),
    ('+254700100012', 'LOAN_REPAID', '{"amount_kes": 8000, "reason": "Inputs"}', '2025-03-03'),
    ('+254700100012', 'LOAN_REPAID', '{"amount_kes": 8000, "reason": "Inputs"}', '2025-09-09'),
    ('+254700100012', 'LOAN_DEFAULTED', '{"amount_kes": 10000, "reason": "Not specified"}', '2025-12-01'),
    ('+254700100013', 'LOAN_REPAID', '{"amount_kes": 20000, "reason": "Inputs"}', '2024-03-25'),
    ('+254700100013', 'LOAN_DEFAULTED', '{"amount_kes": 25000, "reason": "Not specified"}', '2024-11-30'),
    ('+254700100014', 'LOAN_DEFAULTED', '{"amount_kes": 15000, "reason": "Not specified"}', '2024-05-15'),
    ('+254700100014', 'LOAN_DEFAULTED', '{"amount_kes": 10000, "reason": "Not specified"}', '2025-01-20'),
    ('+254700100014', 'LOAN_REPAID', '{"amount_kes": 5000, "reason": "Inputs"}', '2025-08-08'),
    ('+254700100015', 'LOAN_DEFAULTED', '{"amount_kes": 20000, "reason": "Not specified"}', '2024-06-30'),
    ('+254700100015', 'LOAN_DEFAULTED', '{"amount_kes": 20000, "reason": "Not specified"}', '2025-06-30'),
    ('+254700100016', 'LOAN_DEFAULTED', '{"amount_kes": 30000, "reason": "Not specified"}', '2024-04-12'),
    ('+254700100016', 'LOAN_DEFAULTED', '{"amount_kes": 25000, "reason": "Not specified"}', '2025-04-14'),
    ('+254700100016', 'LOAN_DEFAULTED', '{"amount_kes": 20000, "reason": "Not specified"}', '2025-10-10')
) AS e(phone, event_type, event_data, recorded_at)
JOIN farmers f ON f.phone_number = e.phone;
