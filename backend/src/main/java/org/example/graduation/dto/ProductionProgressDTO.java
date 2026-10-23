package org.example.graduation.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ProductionProgressDTO {

    @NotNull(message = "请选择进度日期")
    private LocalDate progressDate;

    private String processName;

    @NotNull(message = "请输入累计完成数量")
    @DecimalMin(value = "0", message = "完成数量不能为负数")
    private BigDecimal completedQuantity;

    private BigDecimal progressPercent;

    @NotBlank(message = "请填写登记人")
    @Size(max = 50, message = "登记人不能超过50个字符")
    private String recorder;

    private String remark;
}