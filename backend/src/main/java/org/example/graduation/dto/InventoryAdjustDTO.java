package org.example.graduation.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class InventoryAdjustDTO {

    @NotBlank(message = "请选择库存类型")
    private String itemType;

    @NotNull(message = "请选择批次")
    private Long batchId;

    @NotNull(message = "请输入调整后可用数量")
    @DecimalMin(value = "0", message = "可用数量不能为负数")
    private BigDecimal targetQuantity;

    @NotBlank(message = "请填写调整原因")
    @Size(max = 200, message = "调整原因不能超过200个字符")
    private String reason;
}