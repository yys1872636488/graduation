-- P2-4: 检测框明细表，并回填历史 SUCCESS 检测结果。

CREATE TABLE IF NOT EXISTS detection_box (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    detection_id BIGINT NOT NULL COMMENT '检测结果ID',
    class_id INT DEFAULT NULL COMMENT '模型类别ID',
    class_name VARCHAR(100) NOT NULL DEFAULT '' COMMENT '缺陷类别',
    confidence DECIMAL(6,4) DEFAULT NULL COMMENT '置信度',
    bbox_x1 DECIMAL(10,2) DEFAULT NULL COMMENT '左上X',
    bbox_y1 DECIMAL(10,2) DEFAULT NULL COMMENT '左上Y',
    bbox_x2 DECIMAL(10,2) DEFAULT NULL COMMENT '右下X',
    bbox_y2 DECIMAL(10,2) DEFAULT NULL COMMENT '右下Y',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_db_detection (detection_id),
    INDEX idx_db_class (class_name),
    CONSTRAINT fk_db_detection FOREIGN KEY (detection_id)
        REFERENCES vision_detection_result (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='机器视觉检测框明细';

INSERT INTO detection_box
    (detection_id, class_id, class_name, confidence, bbox_x1, bbox_y1, bbox_x2, bbox_y2)
SELECT d.id,
       jt.class_id,
       COALESCE(jt.class_name, ''),
       jt.confidence,
       CAST(JSON_EXTRACT(jt.bbox, '$[0]') AS DECIMAL(10,2)),
       CAST(JSON_EXTRACT(jt.bbox, '$[1]') AS DECIMAL(10,2)),
       CAST(JSON_EXTRACT(jt.bbox, '$[2]') AS DECIMAL(10,2)),
       CAST(JSON_EXTRACT(jt.bbox, '$[3]') AS DECIMAL(10,2))
FROM vision_detection_result d
JOIN JSON_TABLE(
        d.detections_json,
        '$[*]' COLUMNS (
            class_id INT PATH '$.class_id',
            class_name VARCHAR(100) PATH '$.class_name',
            confidence DECIMAL(6,4) PATH '$.confidence',
            bbox JSON PATH '$.bbox'
        )
     ) jt
WHERE d.status = 'SUCCESS'
  AND d.detections_json IS NOT NULL
  AND JSON_VALID(d.detections_json)
  AND JSON_LENGTH(d.detections_json) > 0;