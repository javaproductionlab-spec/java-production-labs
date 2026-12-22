IF OBJECT_ID('dbo.lab_orders','U') IS NULL
CREATE TABLE dbo.lab_orders (
    order_id VARCHAR(36) PRIMARY KEY,
    payment_status VARCHAR(16) NOT NULL
);
