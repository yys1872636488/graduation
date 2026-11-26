package org.example.graduation.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AfterSalesItemVO {

    private Long id;
    private Long shipmentItemId;
    private Long finishedBatchId;
    private String finishedBatchNo;
    private BigDecimal quantity;
    private String disposition;
    private Long warehouseId;
}