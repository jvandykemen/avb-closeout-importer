CREATE TABLE IF NOT EXISTS avb_closeout (
  avb_sku        VARCHAR(255) PRIMARY KEY,
  closeout_id    VARCHAR(255) NOT NULL,
  linq_id        INT(10)      NOT NULL,
  avb_status     VARCHAR(255) NOT NULL,
  closeout_type  VARCHAR(255) NOT NULL,
  avb_brand      VARCHAR(255) NOT NULL
);

INSERT INTO avb_closeout
    (avb_sku, closeout_id, linq_id, avb_status, closeout_type, avb_brand)
VALUES
    ('EXISTING-001', 'CO-LEGACY-1', 1, 'Active',   'Hard', 'LegacyBrand'),
    ('EXISTING-002', 'CO-LEGACY-2', 2, 'Inactive', 'Soft', 'LegacyBrand')
ON DUPLICATE KEY UPDATE avb_sku = avb_sku;
