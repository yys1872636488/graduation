package org.example.graduation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.example.graduation.common.BusinessException;
import org.example.graduation.common.ProcurementStatus;
import org.example.graduation.common.ProductionStatus;
import org.example.graduation.common.SalesStatus;
import org.example.graduation.service.InventoryService;
import org.example.graduation.service.ProductionWorkflowService;
import org.example.graduation.dto.FinishedBatchCreateDTO;
import org.example.graduation.dto.FinishedInspectionDTO;
import org.example.graduation.dto.MaterialIssueCreateDTO;
import org.example.graduation.dto.MaterialIssueItemDTO;
import org.example.graduation.dto.MaterialReturnDTO;
import org.example.graduation.dto.MaterialReturnItemDTO;
import org.example.graduation.dto.ProductionProgressDTO;
import org.example.graduation.dto.QualityDispositionDTO;
import org.example.graduation.dto.WorkOrderSaveDTO;
import org.example.graduation.dto.WorkOrderTerminateDTO;
import org.example.graduation.entity.FinishedBatch;
import org.example.graduation.entity.FinishedBatchMaterial;
import org.example.graduation.entity.FinishedInspection;
import org.example.graduation.entity.Material;
import org.example.graduation.entity.MaterialBatch;
import org.example.graduation.entity.MaterialIssue;
import org.example.graduation.entity.MaterialIssueItem;
import org.example.graduation.entity.Product;
import org.example.graduation.entity.ProductSku;
import org.example.graduation.entity.ProductionPlan;
import org.example.graduation.entity.ProductionProgress;
import org.example.graduation.entity.QualityDisposition;
import org.example.graduation.entity.WorkOrder;
import org.example.graduation.mapper.FinishedBatchMapper;
import org.example.graduation.mapper.FinishedBatchMaterialMapper;
import org.example.graduation.mapper.FinishedInspectionMapper;
import org.example.graduation.mapper.MaterialBatchMapper;
import org.example.graduation.mapper.MaterialIssueItemMapper;
import org.example.graduation.mapper.MaterialIssueMapper;
import org.example.graduation.mapper.MaterialMapper;
import org.example.graduation.mapper.ProductMapper;
import org.example.graduation.mapper.ProductSkuMapper;
import org.example.graduation.mapper.ProductionPlanMapper;
import org.example.graduation.mapper.ProductionProgressMapper;
import org.example.graduation.mapper.QualityDispositionMapper;
import org.example.graduation.mapper.WorkOrderMapper;
import org.example.graduation.security.CurrentUserProvider;
import org.example.graduation.service.WorkOrderService;
import org.example.graduation.vo.FinishedBatchMaterialVO;
import org.example.graduation.vo.FinishedBatchVO;
import org.example.graduation.vo.FinishedInspectionVO;
import org.example.graduation.vo.MaterialIssueItemVO;
import org.example.graduation.vo.MaterialIssueVO;
import org.example.graduation.vo.ProductionProgressVO;
import org.example.graduation.vo.ProductionStatusLogVO;
import org.example.graduation.vo.QualityDispositionVO;
import org.example.graduation.vo.WorkOrderVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WorkOrderServiceImpl implements WorkOrderService {

    private static final Set<String> DISPOSITION_TYPES = Set.of(
            ProductionStatus.DISPOSITION_REWORK,
            ProductionStatus.DISPOSITION_RECHECK,
            ProductionStatus.DISPOSITION_SCRAP);

    private record InspectionStat(BigDecimal disposedQuantity,
                                  BigDecimal scrappedQuantity,
                                  BigDecimal recheckedQuantity,
                                  BigDecimal unresolvedQuantity) {
    }

    private final WorkOrderMapper workOrderMapper;
    private final ProductionPlanMapper planMapper;
    private final ProductMapper productMapper;
    private final ProductSkuMapper skuMapper;
    private final MaterialBatchMapper materialBatchMapper;
    private final MaterialMapper materialMapper;
    private final MaterialIssueMapper issueMapper;
    private final MaterialIssueItemMapper issueItemMapper;
    private final ProductionProgressMapper progressMapper;
    private final FinishedInspectionMapper inspectionMapper;
    private final QualityDispositionMapper dispositionMapper;
    private final FinishedBatchMapper batchMapper;
    private final FinishedBatchMaterialMapper batchMaterialMapper;
    private final InventoryService inventoryService;
    private final ProductionWorkflowService workflowService;
    private final CurrentUserProvider currentUserProvider;

    @Override
    public Page<WorkOrderVO> list(Integer page, Integer size, String keyword,
                                  String status, Long planId) {
        Page<WorkOrder> orderPage = workOrderMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<WorkOrder>()
                        .like(StringUtils.hasText(keyword), WorkOrder::getWorkOrderNo, keyword)
                        .eq(StringUtils.hasText(status), WorkOrder::getStatus, status)
                        .eq(planId != null, WorkOrder::getPlanId, planId)
                        .orderByDesc(WorkOrder::getCreatedAt));
        List<WorkOrder> records = orderPage.getRecords();
        Map<Long, Product> products = loadProducts(
                records.stream().map(WorkOrder::getProductId).toList());
        Map<Long, ProductSku> skus = loadSkus(
                records.stream().map(WorkOrder::getSkuId).toList());
        Map<Long, ProductionPlan> plans = loadPlans(
                records.stream().map(WorkOrder::getPlanId).toList());
        Map<Long, BigDecimal> inspectedByOrder = loadInspectedQuantities(
                records.stream().map(WorkOrder::getId).toList());
        Map<Long, BigDecimal> batchedByOrder = loadBatchedQuantities(
                records.stream().map(WorkOrder::getId).toList());
        Map<Long, String> currentProcesses = loadCurrentProcesses(
                records.stream().map(WorkOrder::getId).toList());

        List<WorkOrderVO> vos = records.stream().map(order -> {
            WorkOrderVO vo = baseVO(order, products.get(order.getProductId()),
                    skus.get(order.getSkuId()),
                    order.getPlanId() == null ? null : plans.get(order.getPlanId()));
            BigDecimal inspected = inspectedByOrder.getOrDefault(order.getId(), BigDecimal.ZERO);
            vo.setInspectedQuantity(inspected);
            vo.setUninspectedQuantity(order.getCompletedQuantity()
                    .subtract(inspected).max(BigDecimal.ZERO));
            BigDecimal batched = batchedByOrder.getOrDefault(order.getId(), BigDecimal.ZERO);
            vo.setBatchedQuantity(batched);
            vo.setPendingBatchQuantity(order.getQualifiedQuantity()
                    .subtract(batched).max(BigDecimal.ZERO));
            vo.setCurrentProcess(currentProcesses.get(order.getId()));
            vo.setIssueCount(safeInt(issueMapper.selectCount(new LambdaQueryWrapper<MaterialIssue>()
                    .eq(MaterialIssue::getWorkOrderId, order.getId()))));
            vo.setInspectionCount(safeInt(inspectionMapper.selectCount(
                    new LambdaQueryWrapper<FinishedInspection>()
                            .eq(FinishedInspection::getWorkOrderId, order.getId()))));
            vo.setBatchCount(safeInt(batchMapper.selectCount(
                    new LambdaQueryWrapper<FinishedBatch>()
                            .eq(FinishedBatch::getWorkOrderId, order.getId()))));
            return vo;
        }).toList();

        Page<WorkOrderVO> result = new Page<>(
                orderPage.getCurrent(), orderPage.getSize(), orderPage.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    public WorkOrderVO detail(Long id) {
        WorkOrder order = requireOrder(id);
        Product product = productMapper.selectById(order.getProductId());
        ProductSku sku = skuMapper.selectById(order.getSkuId());
        ProductionPlan plan = order.getPlanId() == null
                ? null : planMapper.selectById(order.getPlanId());

        WorkOrderVO vo = baseVO(order, product, sku, plan);
        List<MaterialIssueVO> issues = loadIssuesForOrder(order.getId());
        List<ProductionProgressVO> progress = loadProgressForOrder(order.getId());
        List<FinishedInspectionVO> inspections = loadInspectionsForOrder(order.getId());
        List<FinishedBatchVO> batches = loadBatchesForOrder(order.getId());
        vo.setIssues(issues);
        vo.setProgressRecords(progress);
        vo.setInspections(inspections);
        vo.setBatches(batches);
        vo.setNetIssuedQuantity(netIssuedQuantity(order.getId()));
        Map<Long, String> inspectionNos = inspections.stream()
                .collect(Collectors.toMap(FinishedInspectionVO::getId,
                        FinishedInspectionVO::getInspectionNo));
        List<QualityDispositionVO> dispositions = dispositionsOf(order.getId()).stream()
                .map(item -> toDispositionVO(item, inspectionNos.get(item.getInspectionId()),
                        order.getWorkOrderNo()))
                .toList();
        vo.setDispositions(dispositions);
        BigDecimal inspected = inspections.stream()
                .filter(item -> ProductionStatus.INSPECTION_FIRST.equals(item.getInspectionType()))
                .map(FinishedInspectionVO::getInspectedQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setInspectedQuantity(inspected);
        vo.setUninspectedQuantity(order.getCompletedQuantity()
                .subtract(inspected).max(BigDecimal.ZERO));
        BigDecimal unresolved = inspections.stream()
                .map(item -> nz(item.getUnresolvedQuantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setUnresolvedQuantity(unresolved);
        BigDecimal batched = batches.stream()
                .map(FinishedBatchVO::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setBatchedQuantity(batched);
        vo.setPendingBatchQuantity(order.getQualifiedQuantity()
                .subtract(batched).max(BigDecimal.ZERO));
        ProductionProgressVO latestProgress = progress.stream()
                .filter(item -> !Integer.valueOf(1).equals(item.getVoided()))
                .reduce((first, second) -> second)
                .orElse(null);
        vo.setCurrentProcess(latestProgress == null ? null : latestProgress.getProcessName());
        vo.setIssueCount(issues.size());
        vo.setInspectionCount(inspections.size());
        vo.setBatchCount(batches.size());
        return vo;
    }

    @Override
    @Transactional
    public WorkOrderVO create(WorkOrderSaveDTO dto) {
        Product product = productMapper.selectById(dto.getProductId());
        ProductSku sku = skuMapper.selectById(dto.getSkuId());
        validateProductSku(product, sku, dto.getProductId(), dto.getSkuId());

        ProductionPlan plan = null;
        if (dto.getPlanId() != null) {
            plan = planMapper.selectById(dto.getPlanId());
            if (plan == null) {
                throw new BusinessException("生产计划不存在");
            }
            if (!ProductionStatus.PLAN_RELEASED.equals(plan.getStatus())
                    && !ProductionStatus.PLAN_IN_PROGRESS.equals(plan.getStatus())) {
                throw new BusinessException("只有已下达的计划可以生成工单，请先下达计划");
            }
            BigDecimal consumed = workOrderMapper.selectList(
                            new LambdaQueryWrapper<WorkOrder>()
                                    .eq(WorkOrder::getPlanId, plan.getId()))
                    .stream()
                    .filter(order -> !ProductionStatus.WO_CANCELLED.equals(order.getStatus()))
                    .map(WorkOrder::getPlannedQuantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (consumed.add(dto.getPlannedQuantity())
                    .compareTo(plan.getPlannedQuantity()) > 0) {
                throw new BusinessException("累计工单数量不能超过计划数量");
            }
        }
        if (dto.getExpectedEndDate() != null && dto.getStartDate() != null
                && dto.getExpectedEndDate().isBefore(dto.getStartDate())) {
            throw new BusinessException("预计完成日期不能早于开始日期");
        }

        WorkOrder order = new WorkOrder();
        order.setWorkOrderNo(generateWorkOrderNo());
        order.setPlanId(dto.getPlanId());
        order.setProductId(dto.getProductId());
        order.setSkuId(dto.getSkuId());
        order.setPlannedQuantity(dto.getPlannedQuantity());
        order.setCompletedQuantity(BigDecimal.ZERO);
        order.setQualifiedQuantity(BigDecimal.ZERO);
        order.setManager(dto.getManager() == null ? "" : dto.getManager());
        order.setStartDate(dto.getStartDate());
        order.setExpectedEndDate(dto.getExpectedEndDate());
        order.setStatus(ProductionStatus.WO_PENDING);
        order.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        order.setCreatedBy(currentUserProvider.getUserId());
        workOrderMapper.insert(order);
        workflowService.log("WORK_ORDER", order.getId(), "",
                ProductionStatus.WO_PENDING, "创建生产工单");

        if (plan != null) {
            workflowService.syncPlanStatus(plan.getId());
        }
        return detail(order.getId());
    }

    @Override
    @Transactional
    public WorkOrderVO update(Long id, WorkOrderSaveDTO dto) {
        WorkOrder order = workOrderMapper.selectForUpdate(id);
        if (order == null) {
            throw new BusinessException("生产工单不存在");
        }
        if (!ProductionStatus.WO_PENDING.equals(order.getStatus())) {
            throw new BusinessException("只有待生产状态的工单可以编辑");
        }
        Long issueCount = issueMapper.selectCount(new LambdaQueryWrapper<MaterialIssue>()
                .eq(MaterialIssue::getWorkOrderId, id));
        if (issueCount != null && issueCount > 0) {
            throw new BusinessException("工单已领料，不能修改；如需调整请先处理领料记录");
        }

        Product product = productMapper.selectById(dto.getProductId());
        ProductSku sku = skuMapper.selectById(dto.getSkuId());
        validateProductSku(product, sku, dto.getProductId(), dto.getSkuId());

        if (order.getPlanId() != null) {
            ProductionPlan plan = planMapper.selectById(order.getPlanId());
            if (plan != null) {
                BigDecimal consumed = workOrderMapper.selectList(
                                new LambdaQueryWrapper<WorkOrder>()
                                        .eq(WorkOrder::getPlanId, plan.getId())
                                        .ne(WorkOrder::getId, order.getId()))
                        .stream()
                        .filter(item -> !ProductionStatus.WO_CANCELLED.equals(item.getStatus()))
                        .map(WorkOrder::getPlannedQuantity)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (consumed.add(dto.getPlannedQuantity())
                        .compareTo(plan.getPlannedQuantity()) > 0) {
                    throw new BusinessException("累计工单数量不能超过计划数量");
                }
            }
        }
        if (dto.getExpectedEndDate() != null && dto.getStartDate() != null
                && dto.getExpectedEndDate().isBefore(dto.getStartDate())) {
            throw new BusinessException("预计完成日期不能早于开始日期");
        }

        order.setProductId(dto.getProductId());
        order.setSkuId(dto.getSkuId());
        order.setPlannedQuantity(dto.getPlannedQuantity());
        order.setManager(dto.getManager() == null ? "" : dto.getManager());
        order.setStartDate(dto.getStartDate());
        order.setExpectedEndDate(dto.getExpectedEndDate());
        order.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        workOrderMapper.updateById(order);
        workflowService.event("WORK_ORDER", order.getId(), order.getStatus(),
                "编辑工单信息");
        if (order.getPlanId() != null) {
            workflowService.syncPlanStatus(order.getPlanId());
        }
        return detail(order.getId());
    }

    @Override
    @Transactional
    public void start(Long id) {
        WorkOrder order = requireOrder(id);
        if (!ProductionStatus.WO_PENDING.equals(order.getStatus())
                && !ProductionStatus.WO_REWORKING.equals(order.getStatus())) {
            throw new BusinessException("当前工单状态不能开始生产");
        }
        Long issueCount = issueMapper.selectCount(new LambdaQueryWrapper<MaterialIssue>()
                .eq(MaterialIssue::getWorkOrderId, order.getId()));
        if (issueCount == null || issueCount == 0) {
            throw new BusinessException("请先登记领料，再开始生产");
        }
        String from = order.getStatus();
        order.setStatus(ProductionStatus.WO_IN_PROGRESS);
        if (order.getActualStartTime() == null) {
            order.setActualStartTime(LocalDateTime.now());
        }
        workOrderMapper.updateById(order);
        workflowService.log("WORK_ORDER", order.getId(), from,
                ProductionStatus.WO_IN_PROGRESS, "开始生产");
        workflowService.syncPlanStatus(order.getPlanId());
    }

    @Override
    @Transactional
    public void cancel(Long id, String reason) {
        WorkOrder order = workOrderMapper.selectForUpdate(id);
        if (order == null) {
            throw new BusinessException("生产工单不存在");
        }
        if (!ProductionStatus.WO_PENDING.equals(order.getStatus())) {
            throw new BusinessException("只有待生产状态的工单可以取消");
        }
        if (!StringUtils.hasText(reason)) {
            throw new BusinessException("请填写取消原因");
        }
        if (reason.trim().length() > 500) {
            throw new BusinessException("取消原因不能超过500个字符");
        }
        if (batchMapper.selectCount(new LambdaQueryWrapper<FinishedBatch>()
                .eq(FinishedBatch::getWorkOrderId, id)) > 0) {
            throw new BusinessException("已生成成品批次，不能取消工单");
        }
        if (inspectionMapper.selectCount(new LambdaQueryWrapper<FinishedInspection>()
                .eq(FinishedInspection::getWorkOrderId, id)) > 0) {
            throw new BusinessException("已有质检记录，不能取消工单");
        }
        autoReturnMaterials(id, "工单取消自动退料");
        String from = order.getStatus();
        order.setStatus(ProductionStatus.WO_CANCELLED);
        order.setCancelReason(reason.trim());
        order.setCancelledBy(currentUserProvider.getUserId());
        order.setCancelledAt(LocalDateTime.now());
        workOrderMapper.updateById(order);
        workflowService.log("WORK_ORDER", order.getId(), from,
                ProductionStatus.WO_CANCELLED, "取消工单：" + order.getCancelReason());
        workflowService.syncPlanStatus(order.getPlanId());
    }

    @Override
    @Transactional
    public WorkOrderVO terminate(Long id, WorkOrderTerminateDTO dto) {
        WorkOrder order = workOrderMapper.selectForUpdate(id);
        if (order == null) {
            throw new BusinessException("生产工单不存在");
        }
        if (!ProductionStatus.WO_IN_PROGRESS.equals(order.getStatus())
                && !ProductionStatus.WO_PENDING_QC.equals(order.getStatus())
                && !ProductionStatus.WO_REWORKING.equals(order.getStatus())) {
            throw new BusinessException("只有生产中、待质检或返工中的工单可以终止");
        }
        if (!StringUtils.hasText(dto.getReason())) {
            throw new BusinessException("请填写终止原因");
        }
        if (dto.getReason().trim().length() > 500) {
            throw new BusinessException("终止原因不能超过500个字符");
        }
        if (batchMapper.selectCount(new LambdaQueryWrapper<FinishedBatch>()
                .eq(FinishedBatch::getWorkOrderId, id)) > 0) {
            throw new BusinessException("已生成成品批次，不能直接终止工单");
        }
        List<FinishedInspection> inspections = inspectionsOf(id);
        BigDecimal qualified = inspections.stream()
                .map(item -> nz(item.getQualifiedQuantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (qualified.compareTo(BigDecimal.ZERO) > 0) {
            throw new BusinessException("已有质检合格数量，请先生成成品批次或处理后再终止");
        }
        BigDecimal unresolved = unresolvedQuantity(id);
        if (unresolved.compareTo(BigDecimal.ZERO) > 0) {
            throw new BusinessException("存在未结不合格数量 "
                    + unresolved.stripTrailingZeros().toPlainString() + "，请先处置");
        }
        BigDecimal actual = dto.getCompletedQuantity();
        if (actual == null) {
            throw new BusinessException("请输入实际完成数量");
        }
        if (actual.compareTo(nz(order.getCompletedQuantity())) < 0) {
            throw new BusinessException("实际完成数量不能小于已报工数量");
        }
        if (actual.compareTo(nz(order.getPlannedQuantity())) > 0) {
            throw new BusinessException("实际完成数量不能超过计划数量");
        }

        autoReturnMaterials(id, "工单终止自动退料");
        String from = order.getStatus();
        order.setCompletedQuantity(actual);
        order.setTerminatedQuantity(nz(order.getPlannedQuantity())
                .subtract(actual).max(BigDecimal.ZERO));
        order.setStatus(ProductionStatus.WO_TERMINATED);
        order.setTerminateReason(dto.getReason().trim());
        order.setTerminatedAt(LocalDateTime.now());
        order.setTerminatedBy(currentUserProvider.getUserId());
        order.setActualEndTime(LocalDateTime.now());
        workOrderMapper.updateById(order);
        workflowService.log("WORK_ORDER", order.getId(), from,
                ProductionStatus.WO_TERMINATED, "终止工单：" + order.getTerminateReason());
        workflowService.syncPlanStatus(order.getPlanId());
        return detail(id);
    }

    private BigDecimal netIssuedQuantity(Long workOrderId) {
        List<MaterialIssue> issues = issueMapper.selectList(
                new LambdaQueryWrapper<MaterialIssue>()
                        .eq(MaterialIssue::getWorkOrderId, workOrderId));
        if (issues.isEmpty()) {
            return BigDecimal.ZERO;
        }
        List<Long> issueIds = issues.stream().map(MaterialIssue::getId).toList();
        return issueItemMapper.selectList(new LambdaQueryWrapper<MaterialIssueItem>()
                        .in(MaterialIssueItem::getIssueId, issueIds))
                .stream()
                .map(item -> nz(item.getQuantity()).subtract(nz(item.getReturnedQuantity())))
                .filter(value -> value.compareTo(BigDecimal.ZERO) > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal unresolvedQuantity(Long workOrderId) {
        List<FinishedInspection> inspections = inspectionsOf(workOrderId);
        if (inspections.isEmpty()) {
            return BigDecimal.ZERO;
        }
        Map<Long, InspectionStat> stats = computeStats(
                inspections, dispositionsOf(workOrderId), inspections);
        return stats.values().stream()
                .map(InspectionStat::unresolvedQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void autoReturnMaterials(Long workOrderId, String reason) {
        List<MaterialIssue> issues = issueMapper.selectList(
                new LambdaQueryWrapper<MaterialIssue>()
                        .eq(MaterialIssue::getWorkOrderId, workOrderId));
        for (MaterialIssue issue : issues) {
            if (SalesStatus.ISSUE_RETURNED.equals(issue.getStatus())) {
                continue;
            }
            List<MaterialIssueItem> items = issueItemMapper.selectList(
                    new LambdaQueryWrapper<MaterialIssueItem>()
                            .eq(MaterialIssueItem::getIssueId, issue.getId()));
            boolean changed = false;
            for (MaterialIssueItem item : items) {
                BigDecimal returned = nz(item.getReturnedQuantity());
                BigDecimal returnable = nz(item.getQuantity()).subtract(returned);
                if (returnable.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                item.setReturnedQuantity(nz(item.getQuantity()));
                issueItemMapper.updateById(item);
                inventoryService.returnMaterial(item.getMaterialBatchId(), returnable,
                        issue.getIssueNo(), reason);
                changed = true;
            }
            if (changed) {
                issue.setStatus(SalesStatus.ISSUE_RETURNED);
                issueMapper.updateById(issue);
            }
        }
    }

    @Override
    public List<ProductionStatusLogVO> statusLogs(Long id) {
        requireOrder(id);
        return workflowService.logs("WORK_ORDER", id);
    }

    @Override
    @Transactional
    public MaterialIssueVO createIssue(Long workOrderId, MaterialIssueCreateDTO dto) {
        WorkOrder order = workOrderMapper.selectForUpdate(workOrderId);
        if (order == null) {
            throw new BusinessException("生产工单不存在");
        }
        if (!ProductionStatus.WO_PENDING.equals(order.getStatus())
                && !ProductionStatus.WO_IN_PROGRESS.equals(order.getStatus())
                && !ProductionStatus.WO_REWORKING.equals(order.getStatus())) {
            throw new BusinessException("当前工单状态不能领料");
        }
        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new BusinessException("请至少添加一条领料明细");
        }

        List<MaterialIssueItemDTO> sorted = new ArrayList<>(dto.getItems());
        sorted.sort(Comparator.comparing(MaterialIssueItemDTO::getMaterialBatchId));

        MaterialIssue issue = new MaterialIssue();
        issue.setIssueNo(generateIssueNo());
        issue.setWorkOrderId(workOrderId);
        issue.setIssueDate(dto.getIssueDate());
        issue.setIssuer(dto.getIssuer() == null ? "" : dto.getIssuer());
        issue.setStatus(SalesStatus.ISSUE_ISSUED);
        issue.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        issue.setCreatedBy(currentUserProvider.getUserId());
        issueMapper.insert(issue);

        for (MaterialIssueItemDTO itemDto : sorted) {
            MaterialBatch batch = materialBatchMapper.selectForUpdate(itemDto.getMaterialBatchId());
            if (batch == null) {
                throw new BusinessException("原材料批次不存在");
            }
            if (!ProcurementStatus.STOCKED.equals(batch.getInspectionStatus())
                    && !ProcurementStatus.DEPLETED.equals(batch.getInspectionStatus())) {
                throw new BusinessException("只有已入库的合格批次可以领料");
            }

            MaterialIssueItem item = new MaterialIssueItem();
            item.setIssueId(issue.getId());
            item.setMaterialBatchId(batch.getId());
            item.setMaterialId(batch.getMaterialId());
            item.setQuantity(itemDto.getQuantity());
            item.setUnit(batch.getUnit());
            item.setRemark(itemDto.getRemark() == null ? "" : itemDto.getRemark());
            issueItemMapper.insert(item);

            // 扣减库存并生成库存流水；库存不足时整个领料事务回滚
            inventoryService.issueMaterial(batch.getId(), itemDto.getQuantity(),
                    issue.getIssueNo(), "生产领料");
        }
        return loadIssuesForOrder(workOrderId).stream()
                .filter(vo -> vo.getId().equals(issue.getId()))
                .findFirst()
                .orElseThrow(() -> new BusinessException("领料单创建失败"));
    }

    @Override
    @Transactional
    public MaterialIssueVO returnIssue(Long issueId, MaterialReturnDTO dto) {
        MaterialIssue issue = issueMapper.selectForUpdate(issueId);
        if (issue == null) {
            throw new BusinessException("领料单不存在");
        }
        if (SalesStatus.ISSUE_RETURNED.equals(issue.getStatus())) {
            throw new BusinessException("该领料单已全部退料");
        }
        WorkOrder order = requireOrder(issue.getWorkOrderId());
        if (ProductionStatus.WO_COMPLETED.equals(order.getStatus())
                || ProductionStatus.WO_TERMINATED.equals(order.getStatus())) {
            throw new BusinessException("工单已结束，不能退料");
        }

        List<MaterialIssueItem> items = issueItemMapper.selectByIssueIdForUpdate(issueId);
        Map<Long, MaterialIssueItem> itemMap = items.stream()
                .collect(Collectors.toMap(MaterialIssueItem::getId, item -> item));
        Set<Long> seen = new HashSet<>();
        for (MaterialReturnItemDTO itemDto : dto.getItems()) {
            if (!seen.add(itemDto.getIssueItemId())) {
                throw new BusinessException("退料明细重复");
            }
            MaterialIssueItem item = itemMap.get(itemDto.getIssueItemId());
            if (item == null) {
                throw new BusinessException("退料明细不属于该领料单");
            }
            BigDecimal returned = item.getReturnedQuantity() == null
                    ? BigDecimal.ZERO : item.getReturnedQuantity();
            BigDecimal returnable = item.getQuantity().subtract(returned);
            if (itemDto.getQuantity().compareTo(returnable) > 0) {
                throw new BusinessException("退料数量不能超过可退数量");
            }
            int updated = issueItemMapper.increaseReturnedQuantity(
                    item.getId(), itemDto.getQuantity());
            if (updated == 0) {
                throw new BusinessException("退料数量不能超过可退数量");
            }
            inventoryService.returnMaterial(item.getMaterialBatchId(), itemDto.getQuantity(),
                    issue.getIssueNo(), "生产退料：" + dto.getReason().trim());
        }

        List<MaterialIssueItem> updated = issueItemMapper.selectByIssueIdForUpdate(issueId);
        boolean allReturned = updated.stream().allMatch(item ->
                item.getReturnedQuantity() != null
                        && item.getReturnedQuantity().compareTo(item.getQuantity()) >= 0);
        issue.setStatus(allReturned
                ? SalesStatus.ISSUE_RETURNED : SalesStatus.ISSUE_PARTIALLY_RETURNED);
        issueMapper.updateById(issue);

        return loadIssuesForOrder(issue.getWorkOrderId()).stream()
                .filter(vo -> vo.getId().equals(issueId))
                .findFirst()
                .orElseThrow(() -> new BusinessException("领料单查询失败"));
    }

    @Override
    public Page<MaterialIssueVO> listIssues(Integer page, Integer size,
                                            String keyword, Long workOrderId) {
        Page<MaterialIssue> issuePage = issueMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<MaterialIssue>()
                        .like(StringUtils.hasText(keyword), MaterialIssue::getIssueNo, keyword)
                        .eq(workOrderId != null, MaterialIssue::getWorkOrderId, workOrderId)
                        .orderByDesc(MaterialIssue::getCreatedAt));
        List<MaterialIssue> records = issuePage.getRecords();
        Map<Long, WorkOrder> orders = loadOrders(
                records.stream().map(MaterialIssue::getWorkOrderId).toList());
        List<MaterialIssueVO> vos = records.stream()
                .map(issue -> {
                    WorkOrder order = orders.get(issue.getWorkOrderId());
                    return toIssueVO(issue,
                            order == null ? null : order.getWorkOrderNo(),
                            order == null ? null : order.getStatus());
                })
                .toList();
        Page<MaterialIssueVO> result = new Page<>(
                issuePage.getCurrent(), issuePage.getSize(), issuePage.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    @Transactional
    public ProductionProgressVO addProgress(Long workOrderId, ProductionProgressDTO dto) {
        WorkOrder order = workOrderMapper.selectForUpdate(workOrderId);
        if (order == null) {
            throw new BusinessException("生产工单不存在");
        }
        if (!ProductionStatus.WO_IN_PROGRESS.equals(order.getStatus())) {
            throw new BusinessException("请先开始生产再登记进度");
        }
        BigDecimal last = order.getCompletedQuantity() == null
                ? BigDecimal.ZERO : order.getCompletedQuantity();
        if (dto.getCompletedQuantity().compareTo(last) < 0) {
            throw new BusinessException("累计完成数量不能小于上次登记数量");
        }
        if (dto.getCompletedQuantity().compareTo(order.getPlannedQuantity()) > 0) {
            throw new BusinessException("完成数量不能超过计划生产数量");
        }

        BigDecimal percent = dto.getProgressPercent();
        if (percent == null) {
            percent = dto.getCompletedQuantity()
                    .multiply(BigDecimal.valueOf(100))
                    .divide(order.getPlannedQuantity(), 2, RoundingMode.HALF_UP);
        }

        ProductionProgress progress = new ProductionProgress();
        progress.setWorkOrderId(workOrderId);
        progress.setProgressDate(dto.getProgressDate());
        progress.setProcessName(dto.getProcessName() == null ? "" : dto.getProcessName());
        progress.setCompletedQuantity(dto.getCompletedQuantity());
        progress.setProgressPercent(percent);
        progress.setRecorder(dto.getRecorder() == null ? "" : dto.getRecorder());
        progress.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        progressMapper.insert(progress);

        order.setCompletedQuantity(dto.getCompletedQuantity());
        if (dto.getCompletedQuantity().compareTo(order.getPlannedQuantity()) >= 0) {
            String from = order.getStatus();
            order.setStatus(ProductionStatus.WO_PENDING_QC);
            if (order.getActualEndTime() == null) {
                order.setActualEndTime(LocalDateTime.now());
            }
            workOrderMapper.updateById(order);
            workflowService.log("WORK_ORDER", order.getId(), from,
                    ProductionStatus.WO_PENDING_QC, "报工完成，转入待质检");
        } else {
            workOrderMapper.updateById(order);
        }
        workflowService.syncPlanStatus(order.getPlanId());
        return toProgressVO(progress, order.getWorkOrderNo());
    }

    @Override
    @Transactional
    public void voidProgress(Long workOrderId, Long progressId, String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new BusinessException("请填写撤销原因");
        }
        if (reason.trim().length() > 200) {
            throw new BusinessException("撤销原因不能超过200个字符");
        }
        WorkOrder order = workOrderMapper.selectForUpdate(workOrderId);
        if (order == null) {
            throw new BusinessException("生产工单不存在");
        }
        if (!ProductionStatus.WO_IN_PROGRESS.equals(order.getStatus())
                && !ProductionStatus.WO_PENDING_QC.equals(order.getStatus())) {
            throw new BusinessException("当前工单状态不能撤销报工");
        }
        ProductionProgress progress = progressMapper.selectById(progressId);
        if (progress == null || !workOrderId.equals(progress.getWorkOrderId())) {
            throw new BusinessException("报工记录不存在");
        }
        if (Integer.valueOf(1).equals(progress.getVoided())) {
            throw new BusinessException("该报工记录已撤销");
        }
        Long inspectionCount = inspectionMapper.selectCount(new LambdaQueryWrapper<FinishedInspection>()
                .eq(FinishedInspection::getWorkOrderId, workOrderId));
        if (inspectionCount != null && inspectionCount > 0) {
            throw new BusinessException("工单已开始成品质检，不能撤销报工");
        }

        List<ProductionProgress> active = progressMapper.selectList(
                new LambdaQueryWrapper<ProductionProgress>()
                        .eq(ProductionProgress::getWorkOrderId, workOrderId)
                        .eq(ProductionProgress::getVoided, 0)
                        .orderByDesc(ProductionProgress::getId));
        if (active.isEmpty() || !active.get(0).getId().equals(progressId)) {
            throw new BusinessException("只能撤销最后一条报工记录");
        }

        progress.setVoided(1);
        progress.setVoidReason(reason.trim());
        progress.setVoidedBy(currentUserProvider.getUserId());
        progress.setVoidedAt(LocalDateTime.now());
        progressMapper.updateById(progress);

        BigDecimal remaining = active.size() > 1
                ? active.get(1).getCompletedQuantity()
                : BigDecimal.ZERO;
        String from = order.getStatus();
        order.setCompletedQuantity(remaining);
        if (ProductionStatus.WO_PENDING_QC.equals(order.getStatus())) {
            order.setStatus(ProductionStatus.WO_IN_PROGRESS);
            order.setActualEndTime(null);
            workOrderMapper.updateById(order);
            workflowService.log("WORK_ORDER", order.getId(), from,
                    ProductionStatus.WO_IN_PROGRESS, "撤销报工，退回生产中：" + reason.trim());
        } else {
            workOrderMapper.updateById(order);
            workflowService.event("WORK_ORDER", order.getId(), from,
                    "撤销报工：" + reason.trim());
        }
        workflowService.syncPlanStatus(order.getPlanId());
    }

    @Override
    @Transactional
    public FinishedInspectionVO addInspection(Long workOrderId, FinishedInspectionDTO dto) {
        WorkOrder order = workOrderMapper.selectForUpdate(workOrderId);
        if (order == null) {
            throw new BusinessException("生产工单不存在");
        }
        if (!ProductionStatus.WO_PENDING_QC.equals(order.getStatus())
                && !ProductionStatus.WO_REWORKING.equals(order.getStatus())) {
            throw new BusinessException("只有待质检或返工中的工单可以进行成品质检");
        }

        String inspectionType = dto.getInspectionType() == null
                ? ProductionStatus.INSPECTION_FIRST
                : dto.getInspectionType().toUpperCase();
        if (!ProductionStatus.INSPECTION_FIRST.equals(inspectionType)
                && !ProductionStatus.INSPECTION_RECHECK.equals(inspectionType)) {
            throw new BusinessException("质检类型不合法");
        }
        BigDecimal total = dto.getQualifiedQuantity().add(dto.getUnqualifiedQuantity());
        if (total.compareTo(dto.getInspectedQuantity()) != 0) {
            throw new BusinessException("合格数量与不合格数量之和必须等于送检数量");
        }

        List<FinishedInspection> existing = inspectionsOf(workOrderId);
        List<QualityDisposition> dispositions = dispositionsOf(workOrderId);
        Long parentInspectionId = null;
        BigDecimal recheckQuantity = BigDecimal.ZERO;
        if (ProductionStatus.INSPECTION_FIRST.equals(inspectionType)) {
            BigDecimal firstInspected = existing.stream()
                    .filter(item -> ProductionStatus.INSPECTION_FIRST.equals(item.getInspectionType()))
                    .map(item -> nz(item.getInspectedQuantity()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (firstInspected.add(dto.getInspectedQuantity())
                    .compareTo(order.getCompletedQuantity()) > 0) {
                throw new BusinessException("送检数量不能超过工单未首检数量");
            }
        } else {
            if (dto.getParentInspectionId() == null) {
                throw new BusinessException("复检必须选择原质检记录");
            }
            FinishedInspection parent = existing.stream()
                    .filter(item -> item.getId().equals(dto.getParentInspectionId()))
                    .findFirst()
                    .orElseThrow(() -> new BusinessException("原质检记录不属于该工单"));
            BigDecimal recheck = dto.getRecheckQuantity();
            if (recheck == null || recheck.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("请输入复检数量");
            }
            if (recheck.compareTo(dto.getInspectedQuantity()) != 0) {
                throw new BusinessException("复检数量必须等于送检数量");
            }
            Map<Long, InspectionStat> stats = computeStats(existing, dispositions, existing);
            BigDecimal unresolved = stats.getOrDefault(parent.getId(),
                    new InspectionStat(BigDecimal.ZERO, BigDecimal.ZERO,
                            BigDecimal.ZERO, BigDecimal.ZERO)).unresolvedQuantity();
            if (recheck.compareTo(unresolved) > 0) {
                throw new BusinessException("复检数量不能超过未结不合格数量 "
                        + unresolved.stripTrailingZeros().toPlainString());
            }
            parentInspectionId = parent.getId();
            recheckQuantity = recheck;
        }

        String result;
        if (dto.getUnqualifiedQuantity().compareTo(BigDecimal.ZERO) == 0) {
            result = ProductionStatus.RESULT_QUALIFIED;
        } else if (dto.getQualifiedQuantity().compareTo(BigDecimal.ZERO) == 0) {
            result = ProductionStatus.RESULT_UNQUALIFIED;
        } else {
            result = ProductionStatus.RESULT_PARTIAL;
        }

        FinishedInspection inspection = new FinishedInspection();
        inspection.setInspectionNo(generateInspectionNo());
        inspection.setInspectionType(inspectionType);
        inspection.setParentInspectionId(parentInspectionId);
        inspection.setRecheckQuantity(recheckQuantity);
        inspection.setWorkOrderId(workOrderId);
        inspection.setProductId(order.getProductId());
        inspection.setSkuId(order.getSkuId());
        inspection.setInspectedQuantity(dto.getInspectedQuantity());
        inspection.setQualifiedQuantity(dto.getQualifiedQuantity());
        inspection.setUnqualifiedQuantity(dto.getUnqualifiedQuantity());
        inspection.setResult(result);
        inspection.setInspector(dto.getInspector() == null ? "" : dto.getInspector());
        inspection.setInspectionTime(dto.getInspectionTime() == null
                ? LocalDateTime.now() : dto.getInspectionTime());
        inspection.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        inspection.setCreatedBy(currentUserProvider.getUserId());
        inspectionMapper.insert(inspection);
        existing.add(inspection);

        Map<Long, InspectionStat> stats = recalculateWorkOrder(order, existing, dispositions,
                ProductionStatus.INSPECTION_RECHECK.equals(inspectionType)
                        ? "成品复检完成" : "成品质检完成");
        return toInspectionVO(inspection, order.getWorkOrderNo(),
                productMapper.selectById(order.getProductId()),
                skuMapper.selectById(order.getSkuId()),
                stats.get(inspection.getId()));
    }

    @Override
    public Page<FinishedInspectionVO> listInspections(Integer page, Integer size, String keyword) {
        Page<FinishedInspection> inspectionPage = inspectionMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<FinishedInspection>()
                        .like(StringUtils.hasText(keyword),
                                FinishedInspection::getInspectionNo, keyword)
                        .orderByDesc(FinishedInspection::getCreatedAt));
        List<FinishedInspection> records = inspectionPage.getRecords();
        Map<Long, WorkOrder> orders = loadOrders(
                records.stream().map(FinishedInspection::getWorkOrderId).toList());
        Map<Long, Product> products = loadProducts(
                records.stream().map(FinishedInspection::getProductId).toList());
        Map<Long, ProductSku> skus = loadSkus(
                records.stream().map(FinishedInspection::getSkuId).toList());
        List<Long> inspectionIds = records.stream().map(FinishedInspection::getId).toList();
        List<QualityDisposition> dispositions = inspectionIds.isEmpty()
                ? List.of()
                : dispositionMapper.selectList(new LambdaQueryWrapper<QualityDisposition>()
                        .in(QualityDisposition::getInspectionId, inspectionIds));
        List<FinishedInspection> children = inspectionIds.isEmpty()
                ? List.of()
                : inspectionMapper.selectList(new LambdaQueryWrapper<FinishedInspection>()
                        .in(FinishedInspection::getParentInspectionId, inspectionIds));
        Map<Long, InspectionStat> stats = computeStats(records, dispositions, children);
        List<FinishedInspectionVO> vos = records.stream()
                .map(item -> toInspectionVO(item,
                        orders.get(item.getWorkOrderId()) == null
                                ? null : orders.get(item.getWorkOrderId()).getWorkOrderNo(),
                        products.get(item.getProductId()),
                        skus.get(item.getSkuId()),
                        stats.get(item.getId())))
                .toList();
        Page<FinishedInspectionVO> result = new Page<>(
                inspectionPage.getCurrent(), inspectionPage.getSize(), inspectionPage.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    public Page<QualityDispositionVO> listDispositions(Integer page, Integer size,
                                                       String keyword, Long workOrderId,
                                                       Long inspectionId) {
        LambdaQueryWrapper<QualityDisposition> wrapper = new LambdaQueryWrapper<QualityDisposition>()
                .eq(workOrderId != null, QualityDisposition::getWorkOrderId, workOrderId)
                .eq(inspectionId != null, QualityDisposition::getInspectionId, inspectionId)
                .and(StringUtils.hasText(keyword), q -> q
                        .like(QualityDisposition::getReason, keyword)
                        .or()
                        .like(QualityDisposition::getHandler, keyword)
                        .or()
                        .like(QualityDisposition::getRemark, keyword))
                .orderByDesc(QualityDisposition::getHandledAt)
                .orderByDesc(QualityDisposition::getId);
        Page<QualityDisposition> dispositionPage = dispositionMapper.selectPage(
                new Page<>(page, size), wrapper);
        List<QualityDisposition> records = dispositionPage.getRecords();
        List<Long> inspectionIds = records.stream()
                .map(QualityDisposition::getInspectionId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, FinishedInspection> inspections = inspectionIds.isEmpty()
                ? Collections.emptyMap()
                : inspectionMapper.selectBatchIds(inspectionIds).stream()
                        .collect(Collectors.toMap(FinishedInspection::getId, item -> item));
        Map<Long, WorkOrder> orders = loadOrders(
                records.stream().map(QualityDisposition::getWorkOrderId).toList());
        List<QualityDispositionVO> vos = records.stream().map(item -> {
            FinishedInspection inspection = inspections.get(item.getInspectionId());
            WorkOrder order = orders.get(item.getWorkOrderId());
            return toDispositionVO(item,
                    inspection == null ? null : inspection.getInspectionNo(),
                    order == null ? null : order.getWorkOrderNo());
        }).toList();
        Page<QualityDispositionVO> result = new Page<>(
                dispositionPage.getCurrent(), dispositionPage.getSize(),
                dispositionPage.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    @Transactional
    public QualityDispositionVO addDisposition(QualityDispositionDTO dto) {
        FinishedInspection inspection = inspectionMapper.selectById(dto.getInspectionId());
        if (inspection == null) {
            throw new BusinessException("成品质检记录不存在");
        }
        String type = dto.getType() == null ? "" : dto.getType().toUpperCase();
        if (!DISPOSITION_TYPES.contains(type)) {
            throw new BusinessException("处理类型不合法");
        }
        WorkOrder order = workOrderMapper.selectForUpdate(inspection.getWorkOrderId());
        if (order == null) {
            throw new BusinessException("生产工单不存在");
        }
        List<FinishedInspection> inspections = inspectionsOf(order.getId());
        List<QualityDisposition> dispositions = dispositionsOf(order.getId());
        Map<Long, InspectionStat> stats = computeStats(inspections, dispositions, inspections);
        InspectionStat stat = stats.getOrDefault(inspection.getId(),
                new InspectionStat(BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO));
        if (stat.disposedQuantity().add(dto.getQuantity())
                .compareTo(nz(inspection.getUnqualifiedQuantity())) > 0) {
            throw new BusinessException("处理数量不能超过该次质检的不合格数量");
        }
        if (dto.getQuantity().compareTo(stat.unresolvedQuantity()) > 0) {
            throw new BusinessException("处理数量不能超过未结不合格数量 "
                    + stat.unresolvedQuantity().stripTrailingZeros().toPlainString());
        }

        QualityDisposition disposition = new QualityDisposition();
        disposition.setInspectionId(inspection.getId());
        disposition.setWorkOrderId(inspection.getWorkOrderId());
        disposition.setType(type);
        disposition.setQuantity(dto.getQuantity());
        disposition.setReason(dto.getReason() == null ? "" : dto.getReason());
        disposition.setHandler(dto.getHandler() == null ? "" : dto.getHandler());
        disposition.setHandledAt(LocalDateTime.now());
        disposition.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        dispositionMapper.insert(disposition);
        dispositions.add(disposition);

        recalculateWorkOrder(order, inspections, dispositions, "不合格品处理：" + type);
        return toDispositionVO(disposition, inspection.getInspectionNo(), order.getWorkOrderNo());
    }

    @Override
    @Transactional
    public FinishedBatchVO createBatch(Long workOrderId, FinishedBatchCreateDTO dto) {
        WorkOrder order = requireOrder(workOrderId);
        BigDecimal qualified = order.getQualifiedQuantity() == null
                ? BigDecimal.ZERO : order.getQualifiedQuantity();
        BigDecimal batched = batchMapper.selectList(new LambdaQueryWrapper<FinishedBatch>()
                        .eq(FinishedBatch::getWorkOrderId, workOrderId))
                .stream().map(FinishedBatch::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = qualified.subtract(batched);
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("没有可生成成品批次的合格数量");
        }

        BigDecimal batchQuantity = dto.getQuantity() == null ? remaining : dto.getQuantity();
        if (batchQuantity.compareTo(BigDecimal.ZERO) <= 0
                || batchQuantity.compareTo(remaining) > 0) {
            throw new BusinessException("本次批次数量必须在1到剩余合格数量 "
                    + remaining.stripTrailingZeros().toPlainString() + " 之间");
        }

        FinishedBatch batch = new FinishedBatch();
        batch.setBatchNo(generateBatchNo());
        batch.setWorkOrderId(workOrderId);
        batch.setProductId(order.getProductId());
        batch.setSkuId(order.getSkuId());
        batch.setQuantity(batchQuantity);
        batch.setStatus(ProductionStatus.BATCH_PENDING_INBOUND);
        batch.setProductionDate(dto.getProductionDate() == null
                ? LocalDate.now() : dto.getProductionDate());
        batch.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        batch.setCreatedBy(currentUserProvider.getUserId());
        batchMapper.insert(batch);

        // 原材料使用量按本次批次数量占合格数量的比例分摊
        BigDecimal ratio = qualified.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO
                : batchQuantity.divide(qualified, 6, RoundingMode.HALF_UP);
        Map<Long, BigDecimal> materialUsage = new HashMap<>();
        List<MaterialIssue> issues = issueMapper.selectList(new LambdaQueryWrapper<MaterialIssue>()
                .eq(MaterialIssue::getWorkOrderId, workOrderId));
        if (!issues.isEmpty()) {
            List<Long> issueIds = issues.stream().map(MaterialIssue::getId).toList();
            List<MaterialIssueItem> items = issueItemMapper.selectList(
                    new LambdaQueryWrapper<MaterialIssueItem>()
                            .in(MaterialIssueItem::getIssueId, issueIds));
            for (MaterialIssueItem item : items) {
                materialUsage.merge(item.getMaterialBatchId(), item.getQuantity(), BigDecimal::add);
            }
        }
        for (Map.Entry<Long, BigDecimal> entry : materialUsage.entrySet()) {
            FinishedBatchMaterial relation = new FinishedBatchMaterial();
            relation.setFinishedBatchId(batch.getId());
            relation.setMaterialBatchId(entry.getKey());
            relation.setQuantity(entry.getValue().multiply(ratio)
                    .setScale(2, RoundingMode.HALF_UP));
            batchMaterialMapper.insert(relation);
        }

        return toBatchVO(batch, order.getWorkOrderNo(),
                productMapper.selectById(order.getProductId()),
                skuMapper.selectById(order.getSkuId()));
    }

    @Override
    public Page<FinishedBatchVO> listBatches(Integer page, Integer size,
                                             String keyword, String status) {
        Page<FinishedBatch> batchPage = batchMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<FinishedBatch>()
                        .like(StringUtils.hasText(keyword), FinishedBatch::getBatchNo, keyword)
                        .eq(StringUtils.hasText(status), FinishedBatch::getStatus, status)
                        .orderByDesc(FinishedBatch::getCreatedAt));
        List<FinishedBatch> records = batchPage.getRecords();
        Map<Long, WorkOrder> orders = loadOrders(
                records.stream().map(FinishedBatch::getWorkOrderId).toList());
        Map<Long, Product> products = loadProducts(
                records.stream().map(FinishedBatch::getProductId).toList());
        Map<Long, ProductSku> skus = loadSkus(
                records.stream().map(FinishedBatch::getSkuId).toList());
        List<FinishedBatchVO> vos = records.stream()
                .map(batch -> toBatchVO(batch,
                        orders.get(batch.getWorkOrderId()) == null
                                ? null : orders.get(batch.getWorkOrderId()).getWorkOrderNo(),
                        products.get(batch.getProductId()),
                        skus.get(batch.getSkuId())))
                .toList();
        Page<FinishedBatchVO> result = new Page<>(
                batchPage.getCurrent(), batchPage.getSize(), batchPage.getTotal());
        result.setRecords(vos);
        return result;
    }

    // ==========================================================
    // 查询与装配
    // ==========================================================

    private List<MaterialIssueVO> loadIssuesForOrder(Long workOrderId) {
        WorkOrder order = workOrderMapper.selectById(workOrderId);
        return issueMapper.selectList(new LambdaQueryWrapper<MaterialIssue>()
                        .eq(MaterialIssue::getWorkOrderId, workOrderId)
                        .orderByAsc(MaterialIssue::getId))
                .stream()
                .map(issue -> toIssueVO(issue,
                        order == null ? null : order.getWorkOrderNo(),
                        order == null ? null : order.getStatus()))
                .toList();
    }

    private MaterialIssueVO toIssueVO(MaterialIssue issue, String workOrderNo, String workOrderStatus) {
        List<MaterialIssueItem> items = issueItemMapper.selectList(
                new LambdaQueryWrapper<MaterialIssueItem>()
                        .eq(MaterialIssueItem::getIssueId, issue.getId())
                        .orderByAsc(MaterialIssueItem::getId));
        Map<Long, MaterialBatch> batches = loadBatches(
                items.stream().map(MaterialIssueItem::getMaterialBatchId).toList());
        Map<Long, Material> materials = loadMaterials(
                items.stream().map(MaterialIssueItem::getMaterialId).toList());
        List<MaterialIssueItemVO> itemVOs = items.stream().map(item -> {
            MaterialBatch batch = batches.get(item.getMaterialBatchId());
            Material material = materials.get(item.getMaterialId());
            return MaterialIssueItemVO.builder()
                    .id(item.getId())
                    .materialBatchId(item.getMaterialBatchId())
                    .batchNo(batch == null ? null : batch.getBatchNo())
                    .materialId(item.getMaterialId())
                    .materialCode(material == null ? null : material.getMaterialCode())
                    .materialName(material == null ? null : material.getName())
                    .quantity(item.getQuantity())
                    .returnedQuantity(item.getReturnedQuantity())
                    .unit(item.getUnit())
                    .remark(item.getRemark())
                    .build();
        }).toList();
        return MaterialIssueVO.builder()
                .id(issue.getId())
                .issueNo(issue.getIssueNo())
                .workOrderId(issue.getWorkOrderId())
                .workOrderNo(workOrderNo)
                .workOrderStatus(workOrderStatus)
                .issueDate(issue.getIssueDate())
                .issuer(issue.getIssuer())
                .status(issue.getStatus())
                .remark(issue.getRemark())
                .createdAt(issue.getCreatedAt())
                .items(itemVOs)
                .build();
    }

    private List<ProductionProgressVO> loadProgressForOrder(Long workOrderId) {
        WorkOrder order = workOrderMapper.selectById(workOrderId);
        return progressMapper.selectList(new LambdaQueryWrapper<ProductionProgress>()
                        .eq(ProductionProgress::getWorkOrderId, workOrderId)
                        .orderByAsc(ProductionProgress::getProgressDate)
                        .orderByAsc(ProductionProgress::getId))
                .stream()
                .map(item -> toProgressVO(item, order == null ? null : order.getWorkOrderNo()))
                .toList();
    }

    private ProductionProgressVO toProgressVO(ProductionProgress progress, String workOrderNo) {
        return ProductionProgressVO.builder()
                .id(progress.getId())
                .workOrderId(progress.getWorkOrderId())
                .workOrderNo(workOrderNo)
                .progressDate(progress.getProgressDate())
                .processName(progress.getProcessName())
                .completedQuantity(progress.getCompletedQuantity())
                .progressPercent(progress.getProgressPercent())
                .recorder(progress.getRecorder())
                .remark(progress.getRemark())
                .voided(progress.getVoided())
                .voidReason(progress.getVoidReason())
                .voidedAt(progress.getVoidedAt())
                .createdAt(progress.getCreatedAt())
                .build();
    }

    private List<FinishedInspection> inspectionsOf(Long workOrderId) {
        return inspectionMapper.selectList(new LambdaQueryWrapper<FinishedInspection>()
                .eq(FinishedInspection::getWorkOrderId, workOrderId)
                .orderByAsc(FinishedInspection::getId));
    }

    private List<QualityDisposition> dispositionsOf(Long workOrderId) {
        return dispositionMapper.selectList(new LambdaQueryWrapper<QualityDisposition>()
                .eq(QualityDisposition::getWorkOrderId, workOrderId)
                .orderByAsc(QualityDisposition::getId));
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private Map<Long, InspectionStat> computeStats(List<FinishedInspection> inspections,
                                                   List<QualityDisposition> dispositions,
                                                   List<FinishedInspection> children) {
        Map<Long, BigDecimal> disposed = new HashMap<>();
        Map<Long, BigDecimal> scrapped = new HashMap<>();
        for (QualityDisposition disposition : dispositions) {
            if (disposition.getInspectionId() == null) {
                continue;
            }
            disposed.merge(disposition.getInspectionId(),
                    nz(disposition.getQuantity()), BigDecimal::add);
            if (ProductionStatus.DISPOSITION_SCRAP.equals(disposition.getType())) {
                scrapped.merge(disposition.getInspectionId(),
                        nz(disposition.getQuantity()), BigDecimal::add);
            }
        }
        Map<Long, BigDecimal> rechecked = new HashMap<>();
        for (FinishedInspection child : children) {
            if (ProductionStatus.INSPECTION_RECHECK.equals(child.getInspectionType())
                    && child.getParentInspectionId() != null) {
                rechecked.merge(child.getParentInspectionId(),
                        nz(child.getRecheckQuantity()), BigDecimal::add);
            }
        }
        Map<Long, InspectionStat> result = new HashMap<>();
        for (FinishedInspection inspection : inspections) {
            BigDecimal unresolved = nz(inspection.getUnqualifiedQuantity())
                    .subtract(nz(scrapped.get(inspection.getId())))
                    .subtract(nz(rechecked.get(inspection.getId())))
                    .max(BigDecimal.ZERO);
            result.put(inspection.getId(), new InspectionStat(
                    nz(disposed.get(inspection.getId())),
                    nz(scrapped.get(inspection.getId())),
                    nz(rechecked.get(inspection.getId())),
                    unresolved));
        }
        return result;
    }

    private Map<Long, InspectionStat> recalculateWorkOrder(WorkOrder order,
                                                           List<FinishedInspection> inspections,
                                                           List<QualityDisposition> dispositions,
                                                           String logMessage) {
        Map<Long, InspectionStat> stats = computeStats(inspections, dispositions, inspections);
        BigDecimal qualified = inspections.stream()
                .map(item -> nz(item.getQualifiedQuantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal firstInspected = inspections.stream()
                .filter(item -> ProductionStatus.INSPECTION_FIRST.equals(item.getInspectionType()))
                .map(item -> nz(item.getInspectedQuantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal unresolved = stats.values().stream()
                .map(InspectionStat::unresolvedQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String nextStatus;
        if (firstInspected.compareTo(nz(order.getCompletedQuantity())) < 0) {
            nextStatus = ProductionStatus.WO_PENDING_QC;
        } else if (unresolved.compareTo(BigDecimal.ZERO) > 0) {
            nextStatus = ProductionStatus.WO_REWORKING;
        } else {
            nextStatus = ProductionStatus.WO_COMPLETED;
        }

        String from = order.getStatus();
        order.setQualifiedQuantity(qualified);
        order.setStatus(nextStatus);
        if (ProductionStatus.WO_COMPLETED.equals(nextStatus)
                && order.getActualEndTime() == null) {
            order.setActualEndTime(LocalDateTime.now());
        }
        workOrderMapper.updateById(order);
        workflowService.log("WORK_ORDER", order.getId(), from, nextStatus, logMessage);
        workflowService.syncPlanStatus(order.getPlanId());
        return stats;
    }

    private List<FinishedInspectionVO> loadInspectionsForOrder(Long workOrderId) {
        WorkOrder order = workOrderMapper.selectById(workOrderId);
        if (order == null) {
            return List.of();
        }
        Product product = productMapper.selectById(order.getProductId());
        ProductSku sku = skuMapper.selectById(order.getSkuId());
        List<FinishedInspection> inspections = inspectionsOf(workOrderId);
        List<QualityDisposition> dispositions = dispositionsOf(workOrderId);
        Map<Long, InspectionStat> stats = computeStats(inspections, dispositions, inspections);
        return inspections.stream()
                .map(item -> toInspectionVO(item, order.getWorkOrderNo(), product, sku,
                        stats.get(item.getId())))
                .toList();
    }

    private FinishedInspectionVO toInspectionVO(FinishedInspection inspection, String workOrderNo,
                                                Product product, ProductSku sku,
                                                InspectionStat stat) {
        return FinishedInspectionVO.builder()
                .id(inspection.getId())
                .inspectionNo(inspection.getInspectionNo())
                .inspectionType(inspection.getInspectionType())
                .parentInspectionId(inspection.getParentInspectionId())
                .recheckQuantity(inspection.getRecheckQuantity())
                .disposedQuantity(stat == null ? BigDecimal.ZERO : stat.disposedQuantity())
                .scrappedQuantity(stat == null ? BigDecimal.ZERO : stat.scrappedQuantity())
                .recheckedQuantity(stat == null ? BigDecimal.ZERO : stat.recheckedQuantity())
                .unresolvedQuantity(stat == null ? BigDecimal.ZERO : stat.unresolvedQuantity())
                .workOrderId(inspection.getWorkOrderId())
                .workOrderNo(workOrderNo)
                .productId(inspection.getProductId())
                .productName(product == null ? null : product.getName())
                .skuId(inspection.getSkuId())
                .skuCode(sku == null ? null : sku.getSkuCode())
                .inspectedQuantity(inspection.getInspectedQuantity())
                .qualifiedQuantity(inspection.getQualifiedQuantity())
                .unqualifiedQuantity(inspection.getUnqualifiedQuantity())
                .result(inspection.getResult())
                .inspector(inspection.getInspector())
                .inspectionTime(inspection.getInspectionTime())
                .remark(inspection.getRemark())
                .createdAt(inspection.getCreatedAt())
                .build();
    }

    private QualityDispositionVO toDispositionVO(QualityDisposition disposition,
                                                 String inspectionNo, String workOrderNo) {
        return QualityDispositionVO.builder()
                .id(disposition.getId())
                .inspectionId(disposition.getInspectionId())
                .inspectionNo(inspectionNo)
                .workOrderId(disposition.getWorkOrderId())
                .workOrderNo(workOrderNo)
                .type(disposition.getType())
                .quantity(disposition.getQuantity())
                .reason(disposition.getReason())
                .handler(disposition.getHandler())
                .handledAt(disposition.getHandledAt())
                .remark(disposition.getRemark())
                .createdAt(disposition.getCreatedAt())
                .build();
    }

    private List<FinishedBatchVO> loadBatchesForOrder(Long workOrderId) {
        WorkOrder order = workOrderMapper.selectById(workOrderId);
        if (order == null) {
            return List.of();
        }
        Product product = productMapper.selectById(order.getProductId());
        ProductSku sku = skuMapper.selectById(order.getSkuId());
        return batchMapper.selectList(new LambdaQueryWrapper<FinishedBatch>()
                        .eq(FinishedBatch::getWorkOrderId, workOrderId)
                        .orderByAsc(FinishedBatch::getId))
                .stream()
                .map(batch -> toBatchVO(batch, order.getWorkOrderNo(), product, sku))
                .toList();
    }

    private FinishedBatchVO toBatchVO(FinishedBatch batch, String workOrderNo,
                                      Product product, ProductSku sku) {
        List<FinishedBatchMaterial> relations = batchMaterialMapper.selectList(
                new LambdaQueryWrapper<FinishedBatchMaterial>()
                        .eq(FinishedBatchMaterial::getFinishedBatchId, batch.getId()));
        Map<Long, MaterialBatch> batches = loadBatches(
                relations.stream().map(FinishedBatchMaterial::getMaterialBatchId).toList());
        Map<Long, Material> materials = loadMaterials(
                batches.values().stream().map(MaterialBatch::getMaterialId).toList());
        List<FinishedBatchMaterialVO> materialVOs = relations.stream().map(relation -> {
            MaterialBatch materialBatch = batches.get(relation.getMaterialBatchId());
            Material material = materialBatch == null
                    ? null : materials.get(materialBatch.getMaterialId());
            return FinishedBatchMaterialVO.builder()
                    .materialBatchId(relation.getMaterialBatchId())
                    .batchNo(materialBatch == null ? null : materialBatch.getBatchNo())
                    .materialCode(material == null ? null : material.getMaterialCode())
                    .materialName(material == null ? null : material.getName())
                    .quantity(relation.getQuantity())
                    .unit(materialBatch == null ? null : materialBatch.getUnit())
                    .build();
        }).toList();
        return FinishedBatchVO.builder()
                .id(batch.getId())
                .batchNo(batch.getBatchNo())
                .workOrderId(batch.getWorkOrderId())
                .workOrderNo(workOrderNo)
                .productId(batch.getProductId())
                .productName(product == null ? null : product.getName())
                .skuId(batch.getSkuId())
                .skuCode(sku == null ? null : sku.getSkuCode())
                .quantity(batch.getQuantity())
                .status(batch.getStatus())
                .productionDate(batch.getProductionDate())
                .warehouseId(batch.getWarehouseId())
                .remark(batch.getRemark())
                .createdAt(batch.getCreatedAt())
                .materials(materialVOs)
                .build();
    }

    private WorkOrderVO baseVO(WorkOrder order, Product product, ProductSku sku,
                               ProductionPlan plan) {
        return WorkOrderVO.builder()
                .id(order.getId())
                .workOrderNo(order.getWorkOrderNo())
                .planId(order.getPlanId())
                .planNo(plan == null ? null : plan.getPlanNo())
                .productId(order.getProductId())
                .productName(product == null ? null : product.getName())
                .skuId(order.getSkuId())
                .skuCode(sku == null ? null : sku.getSkuCode())
                .plannedQuantity(order.getPlannedQuantity())
                .completedQuantity(order.getCompletedQuantity())
                .qualifiedQuantity(order.getQualifiedQuantity())
                .terminatedQuantity(order.getTerminatedQuantity())
                .manager(order.getManager())
                .startDate(order.getStartDate())
                .expectedEndDate(order.getExpectedEndDate())
                .status(order.getStatus())
                .remark(order.getRemark())
                .actualStartTime(order.getActualStartTime())
                .actualEndTime(order.getActualEndTime())
                .cancelReason(order.getCancelReason())
                .terminateReason(order.getTerminateReason())
                .terminatedAt(order.getTerminatedAt())
                .createdAt(order.getCreatedAt())
                .build();
    }

    private WorkOrder requireOrder(Long id) {
        WorkOrder order = workOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException("生产工单不存在");
        }
        return order;
    }

    private void validateProductSku(Product product, ProductSku sku,
                                    Long productId, Long skuId) {
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw new BusinessException("产品不存在或已停用");
        }
        if (sku == null || sku.getStatus() == null || sku.getStatus() != 1) {
            throw new BusinessException("SKU不存在或已停用");
        }
        if (!productId.equals(sku.getProductId())) {
            throw new BusinessException("SKU不属于所选产品");
        }
    }

    private Map<Long, BigDecimal> loadInspectedQuantities(List<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return inspectionMapper.selectList(new LambdaQueryWrapper<FinishedInspection>()
                        .in(FinishedInspection::getWorkOrderId, orderIds)
                        .eq(FinishedInspection::getInspectionType,
                                ProductionStatus.INSPECTION_FIRST))
                .stream()
                .collect(Collectors.groupingBy(FinishedInspection::getWorkOrderId,
                        Collectors.mapping(FinishedInspection::getInspectedQuantity,
                                Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))));
    }

    private Map<Long, String> loadCurrentProcesses(List<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<ProductionProgress> list = progressMapper.selectList(
                new LambdaQueryWrapper<ProductionProgress>()
                        .in(ProductionProgress::getWorkOrderId, orderIds)
                        .eq(ProductionProgress::getVoided, 0));
        Map<Long, ProductionProgress> latest = new HashMap<>();
        for (ProductionProgress item : list) {
            ProductionProgress current = latest.get(item.getWorkOrderId());
            if (current == null
                    || item.getProgressDate().isAfter(current.getProgressDate())
                    || (item.getProgressDate().isEqual(current.getProgressDate())
                        && item.getId() > current.getId())) {
                latest.put(item.getWorkOrderId(), item);
            }
        }
        Map<Long, String> result = new HashMap<>();
        latest.forEach((orderId, progress) ->
                result.put(orderId, progress.getProcessName()));
        return result;
    }

    private Map<Long, BigDecimal> loadBatchedQuantities(List<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return batchMapper.selectList(new LambdaQueryWrapper<FinishedBatch>()
                        .in(FinishedBatch::getWorkOrderId, orderIds))
                .stream()
                .collect(Collectors.groupingBy(FinishedBatch::getWorkOrderId,
                        Collectors.mapping(FinishedBatch::getQuantity,
                                Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))));
    }

    private int safeInt(Long value) {
        return value == null ? 0 : value.intValue();
    }

    private Map<Long, Product> loadProducts(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return productMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(Product::getId, product -> product));
    }

    private Map<Long, ProductSku> loadSkus(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return skuMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(ProductSku::getId, sku -> sku));
    }

    private Map<Long, ProductionPlan> loadPlans(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return planMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(ProductionPlan::getId, plan -> plan));
    }

    private Map<Long, WorkOrder> loadOrders(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return workOrderMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(WorkOrder::getId, order -> order));
    }

    private Map<Long, MaterialBatch> loadBatches(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return materialBatchMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(MaterialBatch::getId, batch -> batch));
    }

    private Map<Long, Material> loadMaterials(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return materialMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(Material::getId, material -> material));
    }

    private String generateWorkOrderNo() {
        String prefix = "WO-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        Long count = workOrderMapper.selectCount(new LambdaQueryWrapper<WorkOrder>()
                .likeRight(WorkOrder::getWorkOrderNo, prefix));
        return prefix + String.format("%03d", (count == null ? 0 : count) + 1);
    }

    private String generateIssueNo() {
        String prefix = "MI-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        Long count = issueMapper.selectCount(new LambdaQueryWrapper<MaterialIssue>()
                .likeRight(MaterialIssue::getIssueNo, prefix));
        return prefix + String.format("%03d", (count == null ? 0 : count) + 1);
    }

    private String generateInspectionNo() {
        String prefix = "FI-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        Long count = inspectionMapper.selectCount(new LambdaQueryWrapper<FinishedInspection>()
                .likeRight(FinishedInspection::getInspectionNo, prefix));
        return prefix + String.format("%03d", (count == null ? 0 : count) + 1);
    }

    private String generateBatchNo() {
        String prefix = "FB-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        Long count = batchMapper.selectCount(new LambdaQueryWrapper<FinishedBatch>()
                .likeRight(FinishedBatch::getBatchNo, prefix));
        return prefix + String.format("%03d", (count == null ? 0 : count) + 1);
    }
}