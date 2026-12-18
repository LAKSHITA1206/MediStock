-- ============================================================================
-- MediStock - Medical Store Inventory Management System
-- MySQL 8.x Database Schema & Sample Dataset
-- ============================================================================

CREATE DATABASE IF NOT EXISTS medistock
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE medistock;

-- Drop child tables first if re-initializing cleanly
DROP TABLE IF EXISTS StockTransactions;
DROP TABLE IF EXISTS Medicines;
DROP TABLE IF EXISTS Suppliers;

-- ----------------------------------------------------------------------------
-- 1. Suppliers Table
-- ----------------------------------------------------------------------------
CREATE TABLE Suppliers (
    supplier_id     INT AUTO_INCREMENT PRIMARY KEY,
    supplier_name   VARCHAR(120) NOT NULL,
    contact_number  VARCHAR(25)  NOT NULL,
    email           VARCHAR(120) NOT NULL UNIQUE,
    address         VARCHAR(255) NOT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ----------------------------------------------------------------------------
-- 2. Medicines Table
-- ----------------------------------------------------------------------------
CREATE TABLE Medicines (
    medicine_id     INT AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(150)   NOT NULL,
    manufacturer    VARCHAR(120)   NOT NULL,
    category        VARCHAR(80)    NOT NULL,
    price           DECIMAL(10, 2) NOT NULL,
    quantity        INT            NOT NULL,
    expiry_date     DATE           NOT NULL,
    medicine_type   VARCHAR(60)    NOT NULL,
    batch_number    VARCHAR(60)    NOT NULL,
    supplier_id     INT            NOT NULL,
    updated_at      DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT uq_medicine_batch UNIQUE (name, batch_number),
    CONSTRAINT fk_medicine_supplier FOREIGN KEY (supplier_id)
        REFERENCES Suppliers(supplier_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT chk_medicine_price CHECK (price > 0),
    CONSTRAINT chk_medicine_qty   CHECK (quantity >= 0)
);

-- ----------------------------------------------------------------------------
-- 3. StockTransactions Table
-- ----------------------------------------------------------------------------
CREATE TABLE StockTransactions (
    transaction_id   INT AUTO_INCREMENT PRIMARY KEY,
    medicine_id      INT         NOT NULL,
    transaction_type VARCHAR(20) NOT NULL,
    quantity         INT         NOT NULL,
    transaction_date DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    notes            VARCHAR(255),

    CONSTRAINT fk_transaction_medicine FOREIGN KEY (medicine_id)
        REFERENCES Medicines(medicine_id)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    CONSTRAINT chk_transaction_type CHECK (transaction_type IN ('PURCHASE', 'SALE', 'ADJUSTMENT')),
    CONSTRAINT chk_transaction_qty  CHECK (quantity > 0)
);

-- Helpful indexes for search and expiry filtering
CREATE INDEX idx_medicines_name     ON Medicines(name);
CREATE INDEX idx_medicines_category ON Medicines(category);
CREATE INDEX idx_medicines_expiry   ON Medicines(expiry_date);
CREATE INDEX idx_transactions_date  ON StockTransactions(transaction_date);

-- ============================================================================
-- Sample Seed Data (Relative dates ensure live expiry alerts on any run date)
-- ============================================================================

INSERT INTO Suppliers (supplier_name, contact_number, email, address) VALUES
('Apex Pharma Distributors',   '+1-800-555-0142', 'orders@apexpharma.com',       '410 Medical Plaza Blvd, Boston, MA'),
('CareLine Health Supplies',   '+1-800-555-0188', 'supply@carelinehealth.com',   '92 Harbor Science Park, Seattle, WA'),
('NovaMed Wholesale Ltd.',     '+1-800-555-0219', 'sales@novamedwholesale.com',  '1800 Meridian Ave, Chicago, IL'),
('VitalCore Lifesciences',     '+1-800-555-0264', 'dispatch@vitalcorebio.com',   '77 Oakridge Industrial Way, Austin, TX'),
('MedBridge Logistics Co.',    '+1-800-555-0305', 'support@medbridgelog.com',    '225 Liberty Parkway, Newark, NJ');

INSERT INTO Medicines
(name, manufacturer, category, price, quantity, expiry_date, medicine_type, batch_number, supplier_id)
VALUES
-- Healthy stock & safe expiry (> 90 days)
('Paracetamol 500mg',         'GlaxoMed',       'Analgesic',        4.50,  145, DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'Tablet',    'PCM-2026-A1', 1),
('Amoxicillin 250mg',         'SunCure Pharma', 'Antibiotic',      12.80,   84, DATE_ADD(CURDATE(), INTERVAL 240 DAY), 'Capsule',   'AMX-2026-B4', 1),
('Metformin 500mg',           'VitaLabs',       'Diabetes',         9.40,  120, DATE_ADD(CURDATE(), INTERVAL 420 DAY), 'Tablet',    'MTF-2026-C2', 3),
('Omeprazole 20mg',           'ApexBio',        'Gastrointestinal', 14.25,  62, DATE_ADD(CURDATE(), INTERVAL 290 DAY), 'Capsule',   'OMP-2026-D9', 2),
('Atorvastatin 10mg',         'CardioShield',   'Cardiovascular',  18.90,   55, DATE_ADD(CURDATE(), INTERVAL 310 DAY), 'Tablet',    'ATV-2026-E3', 4),

-- Low stock (<= 10 units) with safe or near expiry
('Azithromycin 500mg',        'SunCure Pharma', 'Antibiotic',      16.50,    7, DATE_ADD(CURDATE(), INTERVAL 180 DAY), 'Tablet',    'AZM-2026-F1', 1),
('Salbutamol Inhaler',        'RespiraCare',    'Respiratory',     28.00,    4, DATE_ADD(CURDATE(), INTERVAL 210 DAY), 'Inhaler',   'SLB-2026-G5', 2),
('Insulin Glargine Pen',      'VitalCore',      'Diabetes',        45.00,    9, DATE_ADD(CURDATE(), INTERVAL 22 DAY),  'Injection', 'INS-2026-H7', 4),

-- Expiring within 30 days
('Cetirizine Syrup 60ml',     'AllerFree Labs', 'Antihistamine',    7.75,   28, DATE_ADD(CURDATE(), INTERVAL 14 DAY),  'Syrup',     'CTZ-2026-J2', 3),
('Ciprofloxacin Eye Drops',   'OptiMed',        'Ophthalmic',      11.20,   19, DATE_ADD(CURDATE(), INTERVAL 27 DAY),  'Drops',     'CIP-2026-K8', 5),

-- Expiring within 60 days (31-60 days)
('Ibuprofen 400mg',           'GlaxoMed',       'Analgesic',        6.20,   42, DATE_ADD(CURDATE(), INTERVAL 45 DAY),  'Tablet',    'IBU-2026-L3', 1),
('Hydrocortisone Cream 1%',   'DermaPlus',      'Dermatology',      9.90,   30, DATE_ADD(CURDATE(), INTERVAL 54 DAY),  'Ointment',  'HYD-2026-M6', 5),

-- Expiring within 90 days (61-90 days)
('Vitamin D3 60000 IU',       'NutriHealth',    'Supplement',      13.60,   75, DATE_ADD(CURDATE(), INTERVAL 78 DAY),  'Capsule',   'VTD-2026-N1', 2),
('Losartan 50mg',             'CardioShield',   'Cardiovascular',  15.40,   48, DATE_ADD(CURDATE(), INTERVAL 85 DAY),  'Tablet',    'LOS-2026-P4', 4),

-- Already Expired medicines
('Cefixime 200mg',            'NovaMed',        'Antibiotic',      17.00,   16, DATE_SUB(CURDATE(), INTERVAL 12 DAY),  'Tablet',    'CFX-2025-X1', 3),
('Dextromethorphan Syrup',    'RespiraCare',    'Respiratory',      8.80,    6, DATE_SUB(CURDATE(), INTERVAL 40 DAY),  'Syrup',     'DXM-2025-X9', 2);

INSERT INTO StockTransactions (medicine_id, transaction_type, quantity, transaction_date, notes) VALUES
(1,  'PURCHASE',   160, DATE_SUB(NOW(), INTERVAL 10 DAY), 'Opening wholesale restock from Apex Pharma'),
(1,  'SALE',        15, DATE_SUB(NOW(), INTERVAL 5 DAY),  'Dispensed at outpatient pharmacy counter'),
(2,  'PURCHASE',    90, DATE_SUB(NOW(), INTERVAL 9 DAY),  'Monthly antibiotic replenishment'),
(2,  'SALE',         6, DATE_SUB(NOW(), INTERVAL 4 DAY),  'Clinic prescription batch #402'),
(6,  'PURCHASE',    20, DATE_SUB(NOW(), INTERVAL 8 DAY),  'Initial clinic stock'),
(6,  'SALE',        13, DATE_SUB(NOW(), INTERVAL 2 DAY),  'High seasonal demand - low stock alert triggered'),
(7,  'PURCHASE',    12, DATE_SUB(NOW(), INTERVAL 7 DAY),  'Respiratory unit order'),
(7,  'SALE',         8, DATE_SUB(NOW(), INTERVAL 1 DAY),  'Asthma clinic dispensing'),
(8,  'PURCHASE',    15, DATE_SUB(NOW(), INTERVAL 6 DAY),  'Cold-chain insulin batch received'),
(8,  'ADJUSTMENT',   6, DATE_SUB(NOW(), INTERVAL 12 HOUR), 'Stock adjusted after cold-storage audit (-6 units)'),
(11, 'PURCHASE',    50, DATE_SUB(NOW(), INTERVAL 3 DAY),  'General analgesic restock'),
(11, 'SALE',         8, DATE_SUB(NOW(), INTERVAL 4 HOUR), 'Over-the-counter clinic sales');
