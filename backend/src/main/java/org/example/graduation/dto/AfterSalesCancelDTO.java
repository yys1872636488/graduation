package org.example.graduation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AfterSalesCancelDTO {

    @NotBlank(message = "请填写撤销原因")
    @Size(max = 200, message = "撤销原因不能超过200个字符")
    private String reason;
}