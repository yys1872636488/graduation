package org.example.graduation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class MaterialReturnDTO {

    @NotEmpty(message = "请至少添加一条退料明细")
    @Valid
    private List<MaterialReturnItemDTO> items;

    @NotBlank(message = "请填写退料原因")
    @Size(max = 200, message = "退料原因不能超过200个字符")
    private String reason;
}