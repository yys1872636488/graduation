-- P2-2: 核心唯一键、外键与数量 CHECK 约束
-- 执行前已确认：候选唯一键无重复、外键无孤儿、数量无负数。

-- 1. 复合唯一键
ALTER TABLE material_batch
    ADD UNIQUE KEY uk_mb_arrival (arrival_id);

ALTER TABLE shipment_item
    ADD UNIQUE KEY uk_si_shipment_batch (shipment_id, finished_batch_id);

ALTER TABLE material_issue_item
    ADD UNIQUE KEY uk_mii_issue_batch (issue_id, material_batch_id);

ALTER TABLE finished_batch_material
    ADD UNIQUE KEY uk_fbm_batch_material (finished_batch_id, material_batch_id);

-- 2. 核心外键
ALTER TABLE material_batch
    ADD CONSTRAINT fk_mb_material FOREIGN KEY (material_id) REFERENCES material (id),
    ADD CONSTRAINT fk_mb_supplier FOREIGN KEY (supplier_id) REFERENCES supplier (id),
    ADD CONSTRAINT fk_mb_order FOREIGN KEY (purchase_order_id) REFERENCES purchase_order (id),
    ADD CONSTRAINT fk_mb_order_item FOREIGN KEY (purchase_order_item_id) REFERENCES purchase_order_item (id),
    ADD CONSTRAINT fk_mb_arrival FOREIGN KEY (arrival_id) REFERENCES arrival_record (id);

ALTER TABLE purchase_order_item
    ADD CONSTRAINT fk_poi_order FOREIGN KEY (order_id) REFERENCES purchase_order (id),
    ADD CONSTRAINT fk_poi_material FOREIGN KEY (material_id) REFERENCES material (id);

ALTER TABLE shipment
    ADD CONSTRAINT fk_shipment_order FOREIGN KEY (order_id) REFERENCES sales_order (id);

ALTER TABLE shipment_item
    ADD CONSTRAINT fk_si_shipment FOREIGN KEY (shipment_id) REFERENCES shipment (id),
    ADD CONSTRAINT fk_si_batch FOREIGN KEY (finished_batch_id) REFERENCES finished_batch (id),
    ADD CONSTRAINT fk_si_sku FOREIGN KEY (sku_id) REFERENCES product_sku (id);

ALTER TABLE material_issue
    ADD CONSTRAINT fk_mi_work_order FOREIGN KEY (work_order_id) REFERENCES work_order (id);

ALTER TABLE material_issue_item
    ADD CONSTRAINT fk_mii_issue FOREIGN KEY (issue_id) REFERENCES material_issue (id),
    ADD CONSTRAINT fk_mii_batch FOREIGN KEY (material_batch_id) REFERENCES material_batch (id),
    ADD CONSTRAINT fk_mii_material FOREIGN KEY (material_id) REFERENCES material (id);

ALTER TABLE finished_batch
    ADD CONSTRAINT fk_fb_work_order FOREIGN KEY (work_order_id) REFERENCES work_order (id),
    ADD CONSTRAINT fk_fb_product FOREIGN KEY (product_id) REFERENCES product (id),
    ADD CONSTRAINT fk_fb_sku FOREIGN KEY (sku_id) REFERENCES product_sku (id);

ALTER TABLE finished_batch_material
    ADD CONSTRAINT fk_fbm_finished_batch FOREIGN KEY (finished_batch_id) REFERENCES finished_batch (id),
    ADD CONSTRAINT fk_fbm_material_batch FOREIGN KEY (material_batch_id) REFERENCES material_batch (id);

ALTER TABLE material_disposition
    ADD CONSTRAINT fk_md_batch FOREIGN KEY (batch_id) REFERENCES material_batch (id);

ALTER TABLE sales_order_item
    ADD CONSTRAINT fk_soi_order FOREIGN KEY (order_id) REFERENCES sales_order (id),
    ADD CONSTRAINT fk_soi_sku FOREIGN KEY (sku_id) REFERENCES product_sku (id);

ALTER TABLE after_sales_record
    ADD CONSTRAINT fk_as_order FOREIGN KEY (sales_order_id) REFERENCES sales_order (id),
    ADD CONSTRAINT fk_as_shipment FOREIGN KEY (shipment_id) REFERENCES shipment (id),
    ADD CONSTRAINT fk_as_batch FOREIGN KEY (finished_batch_id) REFERENCES finished_batch (id);

ALTER TABLE after_sales_item
    ADD CONSTRAINT fk_asi_record FOREIGN KEY (after_sales_id) REFERENCES after_sales_record (id),
    ADD CONSTRAINT fk_asi_shipment_item FOREIGN KEY (shipment_item_id) REFERENCES shipment_item (id),
    ADD CONSTRAINT fk_asi_batch FOREIGN KEY (finished_batch_id) REFERENCES finished_batch (id);

-- 3. 数量 CHECK（MySQL 8.0.16+ 生效）
ALTER TABLE material_batch
    ADD CONSTRAINT chk_mb_quantity CHECK (quantity >= 0),
    ADD CONSTRAINT chk_mb_available CHECK (available_quantity >= 0);

ALTER TABLE inventory
    ADD CONSTRAINT chk_inv_quantity CHECK (quantity >= 0),
    ADD CONSTRAINT chk_inv_available CHECK (available_quantity >= 0);

ALTER TABLE purchase_order_item
    ADD CONSTRAINT chk_poi_quantity CHECK (quantity >= 0),
    ADD CONSTRAINT chk_poi_received CHECK (received_quantity >= 0);

ALTER TABLE sales_order_item
    ADD CONSTRAINT chk_soi_quantity CHECK (quantity >= 0),
    ADD CONSTRAINT chk_soi_shipped CHECK (shipped_quantity >= 0);

ALTER TABLE shipment_item
    ADD CONSTRAINT chk_si_quantity CHECK (quantity >= 0);

ALTER TABLE material_issue_item
    ADD CONSTRAINT chk_mii_quantity CHECK (quantity >= 0),
    ADD CONSTRAINT chk_mii_returned CHECK (returned_quantity >= 0);

ALTER TABLE finished_batch
    ADD CONSTRAINT chk_fb_quantity CHECK (quantity >= 0);

ALTER TABLE finished_batch_material
    ADD CONSTRAINT chk_fbm_quantity CHECK (quantity >= 0);

ALTER TABLE material_disposition
    ADD CONSTRAINT chk_md_quantity CHECK (quantity >= 0);

ALTER TABLE after_sales_record
    ADD CONSTRAINT chk_as_return CHECK (return_quantity >= 0),
    ADD CONSTRAINT chk_as_accepted CHECK (accepted_quantity >= 0);

ALTER TABLE after_sales_item
    ADD CONSTRAINT chk_asi_quantity CHECK (quantity >= 0);