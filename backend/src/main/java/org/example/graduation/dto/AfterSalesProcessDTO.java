package org.example.graduation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class AfterSalesProcessDTO {

    @NotBlank(message = "请选择处理状态")
    private String status;

    private String conclusion;

    private String acceptanceResult;

    @NotBlank(message = "请填写经办人")
    @Size(max = 50, message = "经办人不能超过50个字符")
    private String handler;

    private String remark;

    @Valid
    private List<AfterSalesDispositionDTO> items;
}