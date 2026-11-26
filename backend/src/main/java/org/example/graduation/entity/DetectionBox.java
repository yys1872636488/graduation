package org.example.graduation.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("detection_box")
public class DetectionBox {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long detectionId;
    private Integer classId;
    private String className;
    private BigDecimal confidence;
    private BigDecimal bboxX1;
    private BigDecimal bboxY1;
    private BigDecimal bboxX2;
    private BigDecimal bboxY2;
    private LocalDateTime createdAt;
}