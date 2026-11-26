package org.example.graduation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AfterSalesDispositionDTO {

    @NotNull(message = "请选择售后明细")
    private Long id;

    @NotBlank(message = "请选择处置方式")
    private String disposition;
}