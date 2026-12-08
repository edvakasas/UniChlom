-- Sample data: two workshops (tenants), their price lists and their users.
-- Every statement only inserts a row that is not there yet, so the same file can run on every start:
-- on a fresh in-memory H2 (mvn spring-boot:run, tests) and on a PostgreSQL database that keeps its data (docker compose).
-- "Autoservisas Alfa" uses the prices from the Stage I design document; "Autoservisas Beta" has its own.

INSERT INTO workshop (id, name, hourly_rate, parts_markup_percent, regular_customer_discount_percent, vat_percent,
                      coefficient_lengvasis, coefficient_visureigis, coefficient_mikroautobusas, discount_rules)
SELECT 'alfa', 'Autoservisas Alfa', 40.00, 20, 5, 21, 1.00, 1.20, 1.30, 'promotion,regularCustomer'
WHERE NOT EXISTS (SELECT 1 FROM workshop WHERE id = 'alfa');

INSERT INTO workshop (id, name, hourly_rate, parts_markup_percent, regular_customer_discount_percent, vat_percent,
                      coefficient_lengvasis, coefficient_visureigis, coefficient_mikroautobusas, discount_rules)
SELECT 'beta', 'Autoservisas Beta', 45.00, 15, 10, 21, 1.00, 1.15, 1.25, 'promotion,regularCustomer'
WHERE NOT EXISTS (SELECT 1 FROM workshop WHERE id = 'beta');

INSERT INTO work_item (id, tenant_id, code, name, norm_hours, shared_operation, shared_operation_hours, promotion_percent)
SELECT 1, 'alfa', 'D01', 'Priekinių stabdžių kaladėlių keitimas', 1.0, 'PRIEKINIAI_RATAI', 0.4, CAST(NULL AS DECIMAL)
WHERE NOT EXISTS (SELECT 1 FROM work_item WHERE id = 1);

INSERT INTO work_item (id, tenant_id, code, name, norm_hours, shared_operation, shared_operation_hours, promotion_percent)
SELECT 2, 'alfa', 'D02', 'Priekinių stabdžių diskų keitimas', 1.6, 'PRIEKINIAI_RATAI', 0.4, CAST(NULL AS DECIMAL)
WHERE NOT EXISTS (SELECT 1 FROM work_item WHERE id = 2);

INSERT INTO work_item (id, tenant_id, code, name, norm_hours, shared_operation, shared_operation_hours, promotion_percent)
SELECT 3, 'alfa', 'D03', 'Variklio alyvos ir filtro keitimas', 0.5, NULL, CAST(NULL AS DECIMAL), CAST(NULL AS DECIMAL)
WHERE NOT EXISTS (SELECT 1 FROM work_item WHERE id = 3);

INSERT INTO work_item (id, tenant_id, code, name, norm_hours, shared_operation, shared_operation_hours, promotion_percent)
SELECT 4, 'alfa', 'D05', 'Kompiuterinė diagnostika', 0.5, NULL, CAST(NULL AS DECIMAL), 20
WHERE NOT EXISTS (SELECT 1 FROM work_item WHERE id = 4);

INSERT INTO work_item (id, tenant_id, code, name, norm_hours, shared_operation, shared_operation_hours, promotion_percent)
SELECT 5, 'beta', 'B01', 'Ratų balansavimas (4 vnt.)', 0.8, NULL, CAST(NULL AS DECIMAL), CAST(NULL AS DECIMAL)
WHERE NOT EXISTS (SELECT 1 FROM work_item WHERE id = 5);

INSERT INTO work_item (id, tenant_id, code, name, norm_hours, shared_operation, shared_operation_hours, promotion_percent)
SELECT 6, 'beta', 'B02', 'Padangų montavimas (4 vnt.)', 1.0, NULL, CAST(NULL AS DECIMAL), 10
WHERE NOT EXISTS (SELECT 1 FROM work_item WHERE id = 6);

INSERT INTO work_item (id, tenant_id, code, name, norm_hours, shared_operation, shared_operation_hours, promotion_percent)
SELECT 7, 'beta', 'B03', 'Pakabos diagnostika', 0.5, NULL, CAST(NULL AS DECIMAL), CAST(NULL AS DECIMAL)
WHERE NOT EXISTS (SELECT 1 FROM work_item WHERE id = 7);

INSERT INTO work_item (id, tenant_id, code, name, norm_hours, shared_operation, shared_operation_hours, promotion_percent)
SELECT 8, 'beta', 'B04', 'Galinių stabdžių kaladėlių keitimas', 1.2, 'GALINIAI_RATAI', 0.4, CAST(NULL AS DECIMAL)
WHERE NOT EXISTS (SELECT 1 FROM work_item WHERE id = 8);

INSERT INTO work_item (id, tenant_id, code, name, norm_hours, shared_operation, shared_operation_hours, promotion_percent)
SELECT 9, 'beta', 'B05', 'Galinių stabdžių diskų keitimas', 1.8, 'GALINIAI_RATAI', 0.4, CAST(NULL AS DECIMAL)
WHERE NOT EXISTS (SELECT 1 FROM work_item WHERE id = 9);

-- Users. Demo password for all four: demo123 (stored only as a BCrypt hash). OWNER = workshop manager, MECHANIC = mechanic.

INSERT INTO app_user (username, password_hash, tenant_id, role)
SELECT 'alfa.vadovas', '{bcrypt}$2a$10$EvVBI8eJclKMEEyQg9tDROj3nKmxEvOlS./aA9JD2NznMfNPFSlJS', 'alfa', 'OWNER'
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'alfa.vadovas');

INSERT INTO app_user (username, password_hash, tenant_id, role)
SELECT 'alfa.meistras', '{bcrypt}$2a$10$EvVBI8eJclKMEEyQg9tDROj3nKmxEvOlS./aA9JD2NznMfNPFSlJS', 'alfa', 'MECHANIC'
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'alfa.meistras');

INSERT INTO app_user (username, password_hash, tenant_id, role)
SELECT 'beta.vadovas', '{bcrypt}$2a$10$EvVBI8eJclKMEEyQg9tDROj3nKmxEvOlS./aA9JD2NznMfNPFSlJS', 'beta', 'OWNER'
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'beta.vadovas');

INSERT INTO app_user (username, password_hash, tenant_id, role)
SELECT 'beta.meistras', '{bcrypt}$2a$10$EvVBI8eJclKMEEyQg9tDROj3nKmxEvOlS./aA9JD2NznMfNPFSlJS', 'beta', 'MECHANIC'
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'beta.meistras');
