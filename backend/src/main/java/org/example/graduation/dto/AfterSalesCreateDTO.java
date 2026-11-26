package org.example.graduation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class AfterSalesCreateDTO {

    @NotNull(message = "请选择销售订单")
    private Long salesOrderId;

    @NotNull(message = "请选择发货单")
    private Long shipmentId;

    private Long finishedBatchId;

    private Long warehouseId;

    @NotBlank(message = "请选择售后类型")
    private String type;

    private String description;

    @NotNull(message = "请选择申请日期")
    private LocalDate applyDate;

    @NotBlank(message = "请填写经办人")
    @Size(max = 50, message = "经办人不能超过50个字符")
    private String handler;

    private String remark;

    @Valid
    private List<AfterSalesItemDTO> items;
}