-- Three starting warehouses. WHERE NOT EXISTS makes this safe to run on every startup.
INSERT INTO warehouses (name) SELECT 'Delhi'     WHERE NOT EXISTS (SELECT 1 FROM warehouses WHERE name = 'Delhi');
INSERT INTO warehouses (name) SELECT 'Mumbai'    WHERE NOT EXISTS (SELECT 1 FROM warehouses WHERE name = 'Mumbai');
INSERT INTO warehouses (name) SELECT 'Bengaluru' WHERE NOT EXISTS (SELECT 1 FROM warehouses WHERE name = 'Bengaluru');
