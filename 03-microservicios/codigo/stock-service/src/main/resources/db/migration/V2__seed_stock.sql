INSERT INTO stock.stock_items (product_id, available)
SELECT id, 100 FROM generate_series(1, 9) AS id
ON CONFLICT (product_id) DO NOTHING;
