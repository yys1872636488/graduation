package org.example.graduation.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class WorkOrderTerminateDTO {

    @NotNull(message = "请输入实际完成数量")
    @DecimalMin(value = "0", message = "实际完成数量不能为负数")
    private BigDecimal completedQuantity;

    @NotBlank(message = "请填写终止原因")
    @Size(max = 500, message = "终止原因不能超过500个字符")
    private String reason;
}