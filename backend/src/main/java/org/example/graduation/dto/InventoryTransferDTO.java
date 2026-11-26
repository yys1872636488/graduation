package org.example.graduation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class InventoryTransferDTO {

    @NotBlank(message = "请选择库存类型")
    private String itemType;

    @NotNull(message = "请选择批次")
    private Long batchId;

    @NotNull(message = "请选择原仓库")
    private Long fromWarehouseId;

    @NotNull(message = "请选择目标仓库")
    private Long toWarehouseId;

    @NotBlank(message = "请填写移库原因")
    @Size(max = 200, message = "移库原因不能超过200个字符")
    private String reason;
}