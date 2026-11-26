package org.example.graduation.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("material_disposition")
public class MaterialDisposition {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long batchId;
    private String disposition;
    private BigDecimal quantity;
    private LocalDate dispositionDate;
    private String reason;
    private String approver;
    private Long createdBy;
    private LocalDateTime createdAt;
}