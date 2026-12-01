-- Copy of the tables from "GRP04 Project DB V01.sql" used by the planting app.
-- Kept in sync by hand; only CREATE DATABASE / USE are left out for H2.

CREATE TABLE ZONES (
    zone_code VARCHAR(5) PRIMARY KEY,
    zone_name VARCHAR(100) NOT NULL,
    rev_no INT NOT NULL DEFAULT 1
);

CREATE TABLE HOUSEHOLDS (
    hh_code VARCHAR(5) PRIMARY KEY,
    reg_date DATE NOT NULL,
    hh_label VARCHAR(100) NOT NULL,
    contact VARCHAR(100) NOT NULL,
    mobile_num VARCHAR(24) NULL,
    address VARCHAR(100) NOT NULL,
    zone_code VARCHAR(5) NOT NULL,
    rev_no INT NOT NULL DEFAULT 1,
    FOREIGN KEY (zone_code) REFERENCES ZONES(zone_code)
);

CREATE TABLE TYPES_LOOKUP (
    type_code VARCHAR(5) PRIMARY KEY,
    plot_type VARCHAR(50) NOT NULL,
    plot_desc VARCHAR(255) NOT NULL,
    rev_no INT NOT NULL DEFAULT 1
);

CREATE TABLE TEXTURES (
    tex_code VARCHAR(5) PRIMARY KEY,
    soil_tex VARCHAR(50) NOT NULL,
    tex_desc VARCHAR(255) NOT NULL,
    tex_guide VARCHAR(255) NOT NULL,
    rev_no INT NOT NULL DEFAULT 1
);

CREATE TABLE MATERIALS (
    mat_code VARCHAR(5) PRIMARY KEY,
    bed_mat VARCHAR(50) NOT NULL,
    mat_desc VARCHAR(255) NOT NULL,
    mat_guide VARCHAR(255) NOT NULL,
    rev_no INT NOT NULL DEFAULT 1
);

CREATE TABLE PLOTS (
    plot_code VARCHAR(5) PRIMARY KEY,
    plot_location VARCHAR(100) NOT NULL,
    plot_area DECIMAL(8,2) NOT NULL,
    type_code VARCHAR(5) NOT NULL,
    rev_no INT NOT NULL DEFAULT 1,
    FOREIGN KEY (type_code) REFERENCES TYPES_LOOKUP(type_code),
    CHECK (plot_area > 0)
);

CREATE TABLE RAISED_BEDS (
    plot_code VARCHAR(5) PRIMARY KEY,
    mat_code VARCHAR(5) NOT NULL,
    bed_height DECIMAL(8,2) NOT NULL,
    rev_no INT NOT NULL DEFAULT 1,
    FOREIGN KEY (plot_code) REFERENCES PLOTS(plot_code),
    FOREIGN KEY (mat_code) REFERENCES MATERIALS(mat_code),
    CHECK (bed_height > 0)
);

CREATE TABLE GROUND_PLOTS (
    plot_code VARCHAR(5) PRIMARY KEY,
    tex_code VARCHAR(5) NOT NULL,
    ph_level DECIMAL(4,2) NULL,
    rev_no INT NOT NULL DEFAULT 1,
    FOREIGN KEY (plot_code) REFERENCES PLOTS(plot_code),
    FOREIGN KEY (tex_code) REFERENCES TEXTURES(tex_code),
    CHECK (ph_level IS NULL OR ph_level BETWEEN 0 AND 14)
);

CREATE TABLE BED_REPAIRS (
    repair_code VARCHAR(5) PRIMARY KEY,
    plot_code VARCHAR(5) NOT NULL,
    repair_date DATE NOT NULL,
    work_desc VARCHAR(255) NOT NULL,
    cost DECIMAL(10,2) NULL,
    rev_no INT NOT NULL DEFAULT 1,
    FOREIGN KEY (plot_code) REFERENCES RAISED_BEDS(plot_code),
    CHECK (cost IS NULL OR cost >= 0)
);

CREATE TABLE ASSIGNMENTS (
    assign_code VARCHAR(5) PRIMARY KEY,
    hh_code VARCHAR(5) NOT NULL,
    plot_code VARCHAR(5) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    remarks VARCHAR(255),
    rev_no INT NOT NULL DEFAULT 1,
    FOREIGN KEY (hh_code) REFERENCES HOUSEHOLDS(hh_code),
    FOREIGN KEY (plot_code) REFERENCES PLOTS(plot_code),
    CHECK (end_date IS NULL OR end_date >= start_date)
);

CREATE TABLE METHODS (
    met_code VARCHAR(5) PRIMARY KEY,
    method VARCHAR(50) NOT NULL,
    met_desc VARCHAR(255) NOT NULL,
    met_guide VARCHAR(255) NOT NULL,
    rev_no INT NOT NULL DEFAULT 1
);

CREATE TABLE CROPS (
    crop_code VARCHAR(5) PRIMARY KEY,
    crop_name VARCHAR(50) NOT NULL,
    variety VARCHAR(255) NOT NULL,
    rev_no INT NOT NULL DEFAULT 1
);

CREATE TABLE PLANTS (
    plant_code VARCHAR(5) PRIMARY KEY,
    assign_code VARCHAR(5),
    crop_code VARCHAR(5),
    plant_date DATE NOT NULL,
    met_code VARCHAR(5) NOT NULL,
    plant_area DECIMAL(5,2) NOT NULL,
    close_date DATE NULL,
    rev_no INT NOT NULL DEFAULT 1,
    FOREIGN KEY (assign_code) REFERENCES ASSIGNMENTS(assign_code),
    FOREIGN KEY (met_code) REFERENCES METHODS(met_code),
    FOREIGN KEY (crop_code) REFERENCES CROPS(crop_code),
    CHECK (plant_area > 0),
    CHECK (close_date IS NULL OR close_date >= plant_date)
);

CREATE TABLE HARVESTS (
    plant_code VARCHAR(5) NOT NULL,
    harvest_seq INT NOT NULL,
    harvest_date DATE NOT NULL,
    qty_kg DECIMAL(9,2) NOT NULL,
    remarks VARCHAR(255) NULL,
    rev_no INT NOT NULL DEFAULT 1,
    PRIMARY KEY (plant_code, harvest_seq),
    FOREIGN KEY (plant_code) REFERENCES PLANTS(plant_code),
    CHECK (harvest_seq > 0),
    CHECK (qty_kg > 0)
);
