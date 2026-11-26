package org.example.graduation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.example.graduation.common.InventoryConstants;
import org.example.graduation.common.ProcurementStatus;
import org.example.graduation.common.ProductionStatus;
import org.example.graduation.common.SalesStatus;
import org.example.graduation.entity.AfterSalesRecord;
import org.example.graduation.entity.ArrivalRecord;
import org.example.graduation.entity.FinishedBatch;
import org.example.graduation.entity.Inventory;
import org.example.graduation.entity.InspectionRecord;
import org.example.graduation.entity.MaterialBatch;
import org.example.graduation.entity.PurchaseOrder;
import org.example.graduation.entity.QualityDisposition;
import org.example.graduation.entity.SalesOrder;
import org.example.graduation.entity.Shipment;
import org.example.graduation.entity.VisionDetectionResult;
import org.example.graduation.entity.WorkOrder;
import org.example.graduation.mapper.AfterSalesRecordMapper;
import org.example.graduation.mapper.ArrivalRecordMapper;
import org.example.graduation.mapper.FinishedBatchMapper;
import org.example.graduation.mapper.InspectionRecordMapper;
import org.example.graduation.mapper.InventoryMapper;
import org.example.graduation.mapper.MaterialBatchMapper;
import org.example.graduation.mapper.PurchaseOrderMapper;
import org.example.graduation.mapper.QualityDispositionMapper;
import org.example.graduation.mapper.SalesOrderMapper;
import org.example.graduation.mapper.ShipmentMapper;
import org.example.graduation.mapper.SysUserMapper;
import org.example.graduation.mapper.VisionDetectionResultMapper;
import org.example.graduation.mapper.WorkOrderMapper;
import org.example.graduation.security.CurrentUserProvider;
import org.example.graduation.service.StatisticsService;
import org.example.graduation.vo.DashboardTodoVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class StatisticsServiceImpl implements StatisticsService {

    private final PurchaseOrderMapper purchaseOrderMapper;
    private final MaterialBatchMapper materialBatchMapper;
    private final WorkOrderMapper workOrderMapper;
    private final FinishedBatchMapper finishedBatchMapper;
    private final InventoryMapper inventoryMapper;
    private final InspectionRecordMapper inspectionRecordMapper;
    private final SalesOrderMapper salesOrderMapper;
    private final ShipmentMapper shipmentMapper;
    private final AfterSalesRecordMapper afterSalesMapper;
    private final ArrivalRecordMapper arrivalRecordMapper;
    private final QualityDispositionMapper qualityDispositionMapper;
    private final VisionDetectionResultMapper visionDetectionResultMapper;
    private final SysUserMapper sysUserMapper;
    private final CurrentUserProvider currentUserProvider;
    private final ObjectMapper objectMapper;

    @Override
    public Map<String, Object> overview() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("purchaseOrderCount", count(purchaseOrderMapper.selectCount(null)));
        result.put("pendingInspectionCount", count(materialBatchMapper.selectCount(
                new LambdaQueryWrapper<MaterialBatch>()
                        .in(MaterialBatch::getInspectionStatus,
                                List.of(ProcurementStatus.PENDING_INSPECTION,
                                        ProcurementStatus.INSPECTING,
                                        ProcurementStatus.PENDING_REVIEW)))));
        result.put("workOrderInProgress", count(workOrderMapper.selectCount(
                new LambdaQueryWrapper<WorkOrder>()
                        .in(WorkOrder::getStatus,
                                List.of(ProductionStatus.WO_IN_PROGRESS,
                                        ProductionStatus.WO_PENDING_QC,
                                        ProductionStatus.WO_REWORKING)))));
        result.put("finishedBatchPendingInbound", count(finishedBatchMapper.selectCount(
                new LambdaQueryWrapper<FinishedBatch>()
                        .eq(FinishedBatch::getStatus, ProductionStatus.BATCH_PENDING_INBOUND))));

        List<Inventory> inventory = inventoryMapper.selectList(null);
        result.put("materialStock", sumStock(inventory, InventoryConstants.ITEM_MATERIAL));
        result.put("finishedStock", sumStock(inventory, InventoryConstants.ITEM_FINISHED));

        result.put("salesOrderCount", count(salesOrderMapper.selectCount(null)));
        result.put("shipmentCount", count(shipmentMapper.selectCount(null)));
        result.put("afterSalesPending", count(afterSalesMapper.selectCount(
                new LambdaQueryWrapper<AfterSalesRecord>()
                        .in(AfterSalesRecord::getStatus,
                                List.of(SalesStatus.AFTER_PENDING,
                                        SalesStatus.AFTER_PROCESSING,
                                        SalesStatus.AFTER_PENDING_ACCEPTANCE)))));
        return result;
    }

    @Override
    public Map<String, Object> quality(LocalDate startDate, LocalDate endDate) {
        LocalDateTime start = startDate == null ? null : startDate.atStartOfDay();
        LocalDateTime end = endDate == null
                ? null : endDate.plusDays(1).atStartOfDay().minusNanos(1);

        List<InspectionRecord> records = inspectionRecordMapper.selectList(
                new LambdaQueryWrapper<InspectionRecord>()
                        .ge(start != null, InspectionRecord::getReviewTime, start)
                        .le(end != null, InspectionRecord::getReviewTime, end)
                        .orderByAsc(InspectionRecord::getReviewTime)
                        .orderByAsc(InspectionRecord::getId));
        Map<Long, InspectionRecord> latestByBatch = new LinkedHashMap<>();
        for (InspectionRecord record : records) {
            latestByBatch.put(record.getBatchId(), record);
        }
        long qualified = latestByBatch.values().stream()
                .filter(record -> ProcurementStatus.QUALIFIED.equals(record.getConclusion()))
                .count();
        long unqualified = latestByBatch.values().stream()
                .filter(record -> ProcurementStatus.UNQUALIFIED.equals(record.getConclusion()))
                .count();
        long onHold = latestByBatch.values().stream()
                .filter(record -> ProcurementStatus.ON_HOLD.equals(record.getConclusion()))
                .count();
        long total = qualified + unqualified;
        BigDecimal passRate = total == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(qualified)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);

        List<MaterialBatch> batches = materialBatchMapper.selectList(null);
        Map<String, Long> qualityStatus = new LinkedHashMap<>();
        Map<String, Long> batchStatus = new LinkedHashMap<>();
        for (MaterialBatch batch : batches) {
            batchStatus.merge(batch.getInspectionStatus(), 1L, Long::sum);
            if (batch.getQualityStatus() != null && !batch.getQualityStatus().isBlank()) {
                qualityStatus.merge(batch.getQualityStatus(), 1L, Long::sum);
            }
        }

        List<VisionDetectionResult> detections = visionDetectionResultMapper.selectList(
                new LambdaQueryWrapper<VisionDetectionResult>()
                        .eq(VisionDetectionResult::getStatus, ProcurementStatus.DETECT_SUCCESS)
                        .ge(start != null, VisionDetectionResult::getCreatedAt, start)
                        .le(end != null, VisionDetectionResult::getCreatedAt, end));
        Map<String, Long> defectClassCount = new LinkedHashMap<>();
        for (VisionDetectionResult detection : detections) {
            if (detection.getDetectionsJson() == null || detection.getDetectionsJson().isBlank()) {
                continue;
            }
            try {
                JsonNode root = objectMapper.readTree(detection.getDetectionsJson());
                if (root == null || !root.isArray()) {
                    continue;
                }
                for (JsonNode item : root) {
                    String className = item.path("class_name").asText("");
                    if (!className.isBlank()) {
                        defectClassCount.merge(className, 1L, Long::sum);
                    }
                }
            } catch (Exception ignored) {
                // 单条检测 JSON 异常不影响整体统计
            }
        }

        long arrivalCount = count(arrivalRecordMapper.selectCount(
                new LambdaQueryWrapper<ArrivalRecord>()
                        .ge(start != null, ArrivalRecord::getArrivalDate, startDate)
                        .le(end != null, ArrivalRecord::getArrivalDate, endDate)));
        long workOrderCompleted = count(workOrderMapper.selectCount(
                new LambdaQueryWrapper<WorkOrder>()
                        .eq(WorkOrder::getStatus, ProductionStatus.WO_COMPLETED)));
        long workOrderReworking = count(workOrderMapper.selectCount(
                new LambdaQueryWrapper<WorkOrder>()
                        .eq(WorkOrder::getStatus, ProductionStatus.WO_REWORKING)));
        long workOrderTerminated = count(workOrderMapper.selectCount(
                new LambdaQueryWrapper<WorkOrder>()
                        .eq(WorkOrder::getStatus, ProductionStatus.WO_TERMINATED)));

        List<QualityDisposition> dispositions = qualityDispositionMapper.selectList(
                new LambdaQueryWrapper<QualityDisposition>()
                        .ge(start != null, QualityDisposition::getHandledAt, start)
                        .le(end != null, QualityDisposition::getHandledAt, end));
        BigDecimal reworkQuantity = dispositions.stream()
                .filter(item -> ProductionStatus.DISPOSITION_REWORK.equals(item.getType()))
                .map(item -> item.getQuantity() == null ? BigDecimal.ZERO : item.getQuantity())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal scrapQuantity = dispositions.stream()
                .filter(item -> ProductionStatus.DISPOSITION_SCRAP.equals(item.getType()))
                .map(item -> item.getQuantity() == null ? BigDecimal.ZERO : item.getQuantity())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("batchStatusCount", batchStatus);
        result.put("qualityStatusCount", qualityStatus);
        result.put("inspectionTotal", latestByBatch.size());
        result.put("qualifiedCount", qualified);
        result.put("unqualifiedCount", unqualified);
        result.put("onHoldCount", onHold);
        result.put("passRate", passRate);
        result.put("passRateNumerator", qualified);
        result.put("passRateDenominator", total);
        result.put("defectClassCount", defectClassCount);
        result.put("arrivalCount", arrivalCount);
        result.put("workOrderCompleted", workOrderCompleted);
        result.put("workOrderReworking", workOrderReworking);
        result.put("workOrderTerminated", workOrderTerminated);
        result.put("reworkQuantity", reworkQuantity);
        result.put("scrapQuantity", scrapQuantity);
        return result;
    }

    @Override
    public List<DashboardTodoVO> todos() {
        Long userId = currentUserProvider.getUserId();
        if (userId == null) {
            return List.of();
        }
        List<String> permissionList = sysUserMapper.selectPermissionsByUserId(userId);
        Set<String> permissions = permissionList == null
                ? Set.of() : new HashSet<>(permissionList);
        List<DashboardTodoVO> todos = new ArrayList<>();

        if (permissions.contains("inspection:detect")) {
            todos.add(todo("pendingInspection", "待检批次",
                    materialBatchMapper.selectCount(new LambdaQueryWrapper<MaterialBatch>()
                            .eq(MaterialBatch::getInspectionStatus, ProcurementStatus.PENDING_INSPECTION)),
                    "/procurement/batches",
                    Map.of("inspectionStatus", ProcurementStatus.PENDING_INSPECTION)));
        }
        if (permissions.contains("inspection:review")) {
            todos.add(todo("pendingReview", "待复核批次",
                    materialBatchMapper.selectCount(new LambdaQueryWrapper<MaterialBatch>()
                            .eq(MaterialBatch::getInspectionStatus, ProcurementStatus.PENDING_REVIEW)),
                    "/inspection/review",
                    Map.of("inspectionStatus", ProcurementStatus.PENDING_REVIEW)));
        }
        if (permissions.contains("production:qc-write")) {
            todos.add(todo("pendingQc", "待质检工单",
                    workOrderMapper.selectCount(new LambdaQueryWrapper<WorkOrder>()
                            .eq(WorkOrder::getStatus, ProductionStatus.WO_PENDING_QC)),
                    "/production/orders",
                    Map.of("status", ProductionStatus.WO_PENDING_QC)));
        }
        if (permissions.contains("inventory:inbound-finished")) {
            todos.add(todo("pendingInbound", "待入库成品批次",
                    finishedBatchMapper.selectCount(new LambdaQueryWrapper<FinishedBatch>()
                            .eq(FinishedBatch::getStatus, ProductionStatus.BATCH_PENDING_INBOUND)),
                    "/warehouse/inbound",
                    Map.of("tab", "finished")));
        }
        if (permissions.contains("sales:ship")) {
            todos.add(todo("pendingShipment", "待发货销售订单",
                    salesOrderMapper.selectCount(new LambdaQueryWrapper<SalesOrder>()
                            .in(SalesOrder::getStatus, List.of(
                                    SalesStatus.ORDER_PENDING_SHIPMENT,
                                    SalesStatus.ORDER_PARTIAL_SHIPPED))),
                    "/sales/orders",
                    Map.of("status", SalesStatus.ORDER_PENDING_SHIPMENT + ","
                            + SalesStatus.ORDER_PARTIAL_SHIPPED)));
        }
        if (permissions.contains("after-sales:handle")) {
            todos.add(todo("pendingAfterSales", "待处理售后",
                    afterSalesMapper.selectCount(new LambdaQueryWrapper<AfterSalesRecord>()
                            .in(AfterSalesRecord::getStatus, List.of(
                                    SalesStatus.AFTER_PENDING,
                                    SalesStatus.AFTER_PROCESSING,
                                    SalesStatus.AFTER_PENDING_ACCEPTANCE))),
                    "/sales/aftersales",
                    Map.of("status", SalesStatus.AFTER_PENDING + ","
                            + SalesStatus.AFTER_PROCESSING + ","
                            + SalesStatus.AFTER_PENDING_ACCEPTANCE)));
        }
        return todos;
    }

    private DashboardTodoVO todo(String key, String title, Long countValue,
                                 String path, Map<String, String> query) {
        return DashboardTodoVO.builder()
                .key(key)
                .title(title)
                .count(count(countValue))
                .path(path)
                .query(query)
                .build();
    }

    private BigDecimal sumStock(List<Inventory> inventory, String itemType) {
        return inventory.stream()
                .filter(item -> itemType.equals(item.getItemType()))
                .map(Inventory::getAvailableQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private long count(Long value) {
        return value == null ? 0L : value;
    }
}