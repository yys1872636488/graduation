package org.example.graduation.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class MaterialReturnItemDTO {

    @NotNull(message = "请选择领料明细")
    private Long issueItemId;

    @NotNull(message = "请输入退料数量")
    @DecimalMin(value = "0.01", message = "退料数量必须大于0")
    private BigDecimal quantity;
}