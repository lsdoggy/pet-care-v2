-- Never infer whether historical KG values actually represented grams.
-- Preserve the original pair when an owner explicitly confirms both values.
ALTER TABLE food_products ADD COLUMN legacy_stock_quantity INT;
ALTER TABLE food_products ADD COLUMN legacy_reorder_threshold INT;
