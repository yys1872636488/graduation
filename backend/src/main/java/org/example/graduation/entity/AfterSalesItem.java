package org.example.graduation.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("after_sales_item")
public class AfterSalesItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long afterSalesId;
    private Long shipmentItemId;
    private Long finishedBatchId;
    private BigDecimal quantity;
    private String disposition;
    private Long warehouseId;
    private LocalDateTime createdAt;
}