-- Test data. Dates are in 2025 so "not in the future" checks never depend on the day the tests run.

INSERT INTO ZONES (zone_code, zone_name) VALUES
('Z01', 'North Quadrant'),
('Z02', 'East Valley');

INSERT INTO TYPES_LOOKUP (type_code, plot_type, plot_desc) VALUES
('GND', 'Ground', 'Ground-level growing plot'),
('RSD', 'Raised', 'Constructed raised bed');

INSERT INTO TEXTURES (tex_code, soil_tex, tex_desc, tex_guide) VALUES
('SDY', 'Sandy', 'Coarse-textured soil with high drainage capacity', 'Requires frequent watering.'),
('LMY', 'Loamy', 'Balanced soil mixture of sand, silt, and clay', 'Maintain regular mulching.'),
('CLY', 'Clayey', 'Fine-textured dense soil with high nutrient retention', 'Aerate regularly.');

INSERT INTO MATERIALS (mat_code, bed_mat, mat_desc, mat_guide) VALUES
('WOD', 'Wood', 'Untreated cedar or redwood frames', 'Inspect annually for rot.'),
('CON', 'Concrete', 'Pre-cast concrete block perimeters', 'Check for cracks.'),
('MET', 'Metal', 'Corrugated galvanized steel', 'Keep edge linings intact.');

INSERT INTO METHODS (met_code, method, met_desc, met_guide) VALUES
('DIR', 'Direct', 'Seeds sown directly into the plot', 'Sow at the recommended depth.'),
('TRN', 'Transplant', 'Nursery seedlings moved into the plot', 'Harden off seedlings first.');

-- C001 and C004 are the same crop with different varieties (repeated crop name, different code).
INSERT INTO CROPS (crop_code, crop_name, variety) VALUES
('C001', 'Tomato', 'Roma VF'),
('C002', 'Lettuce', 'Grand Rapids'),
('C003', 'Carrot', 'Nantes'),
('C004', 'Tomato', 'General variety');

INSERT INTO HOUSEHOLDS (hh_code, reg_date, hh_label, contact, mobile_num, address, zone_code) VALUES
('H001', '2024-12-01', 'Santos Family', 'Juan Santos', '+639171234567', '124 Rizal Ave', 'Z01'),
('H002', '2024-12-05', 'Cruz Household', 'Maria Cruz', NULL, '45 Mabini St', 'Z02'),
('H003', '2024-12-10', 'Reyes Homestead', 'Robert Reyes', NULL, '78 Luna St', 'Z01');

INSERT INTO PLOTS (plot_code, plot_location, plot_area, type_code) VALUES
('P001', 'Sector A - Row 1', 15.25, 'GND'),
('P002', 'Sector A - Row 2', 20.00, 'GND'),
('P003', 'Terrace B - Bed 1', 6.00, 'RSD'),
('P004', 'Terrace B - Bed 2', 8.50, 'RSD');

-- P002 has an unassessed pH (blank, not zero).
INSERT INTO GROUND_PLOTS (plot_code, tex_code, ph_level) VALUES
('P001', 'LMY', 6.50),
('P002', 'CLY', NULL);

INSERT INTO RAISED_BEDS (plot_code, mat_code, bed_height) VALUES
('P003', 'WOD', 30.00),
('P004', 'CON', 45.00);

-- R002 has an unknown expense (blank, not zero). P004 has no repairs.
INSERT INTO BED_REPAIRS (repair_code, plot_code, repair_date, work_desc, cost) VALUES
('R001', 'P003', '2025-03-02', 'Replaced rotten side board', 850.00),
('R002', 'P003', '2025-08-10', 'Tightened corner brackets', NULL);

-- P003 was reassigned: A002 (Cruz) ended, then A003 (Reyes) started the next day.
INSERT INTO ASSIGNMENTS (assign_code, hh_code, plot_code, start_date, end_date, remarks) VALUES
('A001', 'H001', 'P001', '2025-01-01', NULL, NULL),
('A002', 'H002', 'P003', '2025-02-01', '2025-06-30', 'Released after root trial'),
('A003', 'H003', 'P003', '2025-07-01', NULL, NULL),
('A004', 'H002', 'P002', '2025-03-01', '2025-12-31', NULL),
('A005', 'H003', 'P004', '2025-01-01', NULL, NULL);

INSERT INTO PLANTS (plant_code, assign_code, crop_code, plant_date, met_code, plant_area, close_date) VALUES
('PL01', 'A001', 'C002', '2025-02-01', 'DIR', 10.50, '2025-04-10'),
('PL02', 'A002', 'C003', '2025-02-20', 'DIR', 5.00, '2025-06-01'),
('PL03', 'A003', 'C001', '2025-07-15', 'TRN', 4.00, NULL),
('PL04', 'A001', 'C001', '2025-05-01', 'TRN', 6.00, NULL),
('PL05', 'A004', 'C004', '2025-03-10', 'DIR', 8.00, NULL);

INSERT INTO HARVESTS (plant_code, harvest_seq, harvest_date, qty_kg, remarks) VALUES
('PL01', 1, '2025-03-15', 12.45, 'First picking'),
('PL01', 2, '2025-04-05', 28.30, NULL),
('PL02', 1, '2025-05-28', 42.10, NULL),
('PL04', 1, '2025-07-01', 3.20, NULL);
