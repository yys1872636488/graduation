package org.example.graduation.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AfterSalesItemDTO {

    @NotNull(message = "请选择发货明细")
    private Long shipmentItemId;

    @NotNull(message = "请选择成品批次")
    private Long finishedBatchId;

    @NotNull(message = "请输入退货数量")
    @DecimalMin(value = "0.01", message = "退货数量必须大于0")
    private BigDecimal quantity;
}