package org.example.graduation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.example.graduation.common.BusinessException;
import org.example.graduation.common.InventoryConstants;
import org.example.graduation.common.ProcurementStatus;
import org.example.graduation.common.ProductionStatus;
import org.example.graduation.entity.FinishedBatch;
import org.example.graduation.entity.Inventory;
import org.example.graduation.entity.InventoryTransaction;
import org.example.graduation.entity.Material;
import org.example.graduation.entity.MaterialBatch;
import org.example.graduation.entity.MaterialIssueItem;
import org.example.graduation.entity.Product;
import org.example.graduation.entity.ProductSku;
import org.example.graduation.entity.Warehouse;
import org.example.graduation.mapper.FinishedBatchMapper;
import org.example.graduation.mapper.InventoryMapper;
import org.example.graduation.mapper.InventoryTransactionMapper;
import org.example.graduation.mapper.MaterialBatchMapper;
import org.example.graduation.mapper.MaterialIssueItemMapper;
import org.example.graduation.mapper.MaterialMapper;
import org.example.graduation.mapper.ProductMapper;
import org.example.graduation.mapper.ProductSkuMapper;
import org.example.graduation.mapper.WarehouseMapper;
import org.example.graduation.security.CurrentUserProvider;
import org.example.graduation.service.BusinessSequenceService;
import org.example.graduation.service.InventoryService;
import org.example.graduation.vo.InventoryTransactionVO;
import org.example.graduation.vo.InventoryVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InventoryServiceImpl implements InventoryService {

    private final InventoryMapper inventoryMapper;
    private final InventoryTransactionMapper transactionMapper;
    private final MaterialBatchMapper materialBatchMapper;
    private final FinishedBatchMapper finishedBatchMapper;
    private final MaterialMapper materialMapper;
    private final ProductSkuMapper skuMapper;
    private final ProductMapper productMapper;
    private final WarehouseMapper warehouseMapper;
    private final MaterialIssueItemMapper issueItemMapper;
    private final CurrentUserProvider currentUserProvider;
    private final BusinessSequenceService sequenceService;

    @Override
    public Page<InventoryVO> list(Integer page, Integer size, Long warehouseId,
                                  String itemType, String keyword) {
        LambdaQueryWrapper<Inventory> wrapper = new LambdaQueryWrapper<Inventory>()
                .eq(warehouseId != null, Inventory::getWarehouseId, warehouseId)
                .eq(StringUtils.hasText(itemType), Inventory::getItemType, itemType)
                .orderByDesc(Inventory::getUpdatedAt);
        if (StringUtils.hasText(keyword)) {
            List<Long> materialBatchIds = materialBatchMapper.selectList(
                            new LambdaQueryWrapper<MaterialBatch>()
                                    .like(MaterialBatch::getBatchNo, keyword))
                    .stream().map(MaterialBatch::getId).toList();
            List<Long> finishedBatchIds = finishedBatchMapper.selectList(
                            new LambdaQueryWrapper<FinishedBatch>()
                                    .like(FinishedBatch::getBatchNo, keyword))
                    .stream().map(FinishedBatch::getId).toList();
            List<Long> allIds = new java.util.ArrayList<>();
            allIds.addAll(materialBatchIds);
            allIds.addAll(finishedBatchIds);
            if (allIds.isEmpty()) {
                return emptyPage(page, size);
            }
            wrapper.in(Inventory::getBatchId, allIds);
        }

        Page<Inventory> inventoryPage = inventoryMapper.selectPage(
                new Page<>(page, size), wrapper);
        List<Inventory> records = inventoryPage.getRecords();
        Map<Long, Warehouse> warehouses = loadWarehouses(
                records.stream().map(Inventory::getWarehouseId).toList());
        Map<Long, MaterialBatch> materialBatches = loadMaterialBatches(
                records.stream()
                        .filter(item -> InventoryConstants.ITEM_MATERIAL.equals(item.getItemType()))
                        .map(Inventory::getBatchId).toList());
        Map<Long, FinishedBatch> finishedBatches = loadFinishedBatches(
                records.stream()
                        .filter(item -> InventoryConstants.ITEM_FINISHED.equals(item.getItemType()))
                        .map(Inventory::getBatchId).toList());
        Map<Long, Material> materials = loadMaterials(
                materialBatches.values().stream().map(MaterialBatch::getMaterialId).toList());
        Map<Long, ProductSku> skus = loadSkus(
                finishedBatches.values().stream().map(FinishedBatch::getSkuId).toList());
        Map<Long, Product> products = loadProducts(
                skus.values().stream().map(ProductSku::getProductId).toList());

        List<InventoryVO> vos = records.stream()
                .map(item -> {
                    boolean materialType = InventoryConstants.ITEM_MATERIAL.equals(item.getItemType());
                    return toVO(item, warehouses.get(item.getWarehouseId()),
                            materialType ? materialBatches.get(item.getBatchId()) : null,
                            materialType ? null : finishedBatches.get(item.getBatchId()),
                            materials.get(item.getMaterialId()),
                            skus.get(item.getSkuId()),
                            products.get(item.getSkuId()));
                })
                .toList();
        Page<InventoryVO> result = new Page<>(
                inventoryPage.getCurrent(), inventoryPage.getSize(), inventoryPage.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    public Page<InventoryTransactionVO> listTransactions(Integer page, Integer size,
                                                         Long warehouseId, String businessType,
                                                         String keyword) {
        Page<InventoryTransaction> transactionPage = transactionMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<InventoryTransaction>()
                        .eq(warehouseId != null, InventoryTransaction::getWarehouseId, warehouseId)
                        .eq(StringUtils.hasText(businessType),
                                InventoryTransaction::getBusinessType, businessType)
                        .and(StringUtils.hasText(keyword), q -> q
                                .like(InventoryTransaction::getTransactionNo, keyword)
                                .or()
                                .like(InventoryTransaction::getBusinessNo, keyword))
                        .orderByDesc(InventoryTransaction::getCreatedAt));
        List<InventoryTransaction> records = transactionPage.getRecords();
        Map<Long, Warehouse> warehouses = loadWarehouses(
                records.stream().map(InventoryTransaction::getWarehouseId).toList());
        Map<Long, MaterialBatch> materialBatches = loadMaterialBatches(
                records.stream()
                        .filter(item -> InventoryConstants.ITEM_MATERIAL.equals(item.getItemType()))
                        .map(InventoryTransaction::getBatchId).toList());
        Map<Long, FinishedBatch> finishedBatches = loadFinishedBatches(
                records.stream()
                        .filter(item -> InventoryConstants.ITEM_FINISHED.equals(item.getItemType()))
                        .map(InventoryTransaction::getBatchId).toList());
        Map<Long, Material> materials = loadMaterials(
                records.stream().map(InventoryTransaction::getMaterialId).toList());
        Map<Long, ProductSku> skus = loadSkus(
                records.stream().map(InventoryTransaction::getSkuId).toList());

        List<InventoryTransactionVO> vos = records.stream().map(item -> {
            boolean materialType = InventoryConstants.ITEM_MATERIAL.equals(item.getItemType());
            MaterialBatch materialBatch = materialType
                    ? materialBatches.get(item.getBatchId()) : null;
            FinishedBatch finishedBatch = materialType
                    ? null : finishedBatches.get(item.getBatchId());
            String batchNo = materialBatch != null ? materialBatch.getBatchNo()
                    : (finishedBatch == null ? null : finishedBatch.getBatchNo());
            return InventoryTransactionVO.builder()
                    .id(item.getId())
                    .transactionNo(item.getTransactionNo())
                    .warehouseId(item.getWarehouseId())
                    .warehouseName(warehouses.get(item.getWarehouseId()) == null
                            ? null : warehouses.get(item.getWarehouseId()).getName())
                    .itemType(item.getItemType())
                    .materialId(item.getMaterialId())
                    .materialName(materials.get(item.getMaterialId()) == null
                            ? null : materials.get(item.getMaterialId()).getName())
                    .skuId(item.getSkuId())
                    .skuCode(skus.get(item.getSkuId()) == null
                            ? null : skus.get(item.getSkuId()).getSkuCode())
                    .batchId(item.getBatchId())
                    .batchNo(batchNo)
                    .businessType(item.getBusinessType())
                    .direction(item.getDirection())
                    .quantity(item.getQuantity())
                    .beforeQuantity(item.getBeforeQuantity())
                    .afterQuantity(item.getAfterQuantity())
                    .businessNo(item.getBusinessNo())
                    .operatorId(item.getOperatorId())
                    .remark(item.getRemark())
                    .createdAt(item.getCreatedAt())
                    .build();
        }).toList();
        Page<InventoryTransactionVO> result = new Page<>(
                transactionPage.getCurrent(), transactionPage.getSize(), transactionPage.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    @Transactional
    public Map<String, Object> reconcile() {
        List<Map<String, Object>> fixes = new ArrayList<>();
        int materialChecked = 0;
        int materialFixed = 0;
        for (MaterialBatch batch : materialBatchMapper.selectList(null)) {
            materialChecked++;
            BigDecimal expected = inventoryMapper.selectList(
                            new LambdaQueryWrapper<Inventory>()
                                    .eq(Inventory::getItemType, InventoryConstants.ITEM_MATERIAL)
                                    .eq(Inventory::getBatchId, batch.getId()))
                    .stream()
                    .map(Inventory::getAvailableQuantity)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal before = batch.getAvailableQuantity() == null
                    ? BigDecimal.ZERO : batch.getAvailableQuantity();
            String beforeStatus = batch.getInspectionStatus();
            String afterStatus = beforeStatus;
            if (expected.compareTo(BigDecimal.ZERO) == 0
                    && ProcurementStatus.STOCKED.equals(beforeStatus)) {
                afterStatus = ProcurementStatus.DEPLETED;
            } else if (expected.compareTo(BigDecimal.ZERO) > 0
                    && ProcurementStatus.DEPLETED.equals(beforeStatus)) {
                afterStatus = ProcurementStatus.STOCKED;
            }
            if (before.compareTo(expected) != 0 || !afterStatus.equals(beforeStatus)) {
                batch.setAvailableQuantity(expected);
                batch.setInspectionStatus(afterStatus);
                materialBatchMapper.updateById(batch);
                materialFixed++;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("itemType", InventoryConstants.ITEM_MATERIAL);
                item.put("batchNo", batch.getBatchNo());
                item.put("beforeAvailable", before);
                item.put("afterAvailable", expected);
                item.put("beforeStatus", beforeStatus);
                item.put("afterStatus", afterStatus);
                item.put("action", "按库存余额重算批次可用数量");
                fixes.add(item);
            }
        }

        int finishedChecked = 0;
        int finishedFixed = 0;
        for (FinishedBatch batch : finishedBatchMapper.selectList(null)) {
            finishedChecked++;
            BigDecimal expected = inventoryMapper.selectList(
                            new LambdaQueryWrapper<Inventory>()
                                    .eq(Inventory::getItemType, InventoryConstants.ITEM_FINISHED)
                                    .eq(Inventory::getBatchId, batch.getId()))
                    .stream()
                    .map(Inventory::getAvailableQuantity)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            String beforeStatus = batch.getStatus();
            String afterStatus = beforeStatus;
            if (expected.compareTo(BigDecimal.ZERO) == 0
                    && ProductionStatus.BATCH_AVAILABLE.equals(beforeStatus)) {
                afterStatus = ProductionStatus.BATCH_DEPLETED;
            } else if (expected.compareTo(BigDecimal.ZERO) > 0
                    && ProductionStatus.BATCH_DEPLETED.equals(beforeStatus)) {
                afterStatus = ProductionStatus.BATCH_AVAILABLE;
            }
            if (!afterStatus.equals(beforeStatus)) {
                batch.setStatus(afterStatus);
                finishedBatchMapper.updateById(batch);
                finishedFixed++;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("itemType", InventoryConstants.ITEM_FINISHED);
                item.put("batchNo", batch.getBatchNo());
                item.put("beforeAvailable", expected);
                item.put("afterAvailable", expected);
                item.put("beforeStatus", beforeStatus);
                item.put("afterStatus", afterStatus);
                item.put("action", "按库存余额修正成品批次状态");
                fixes.add(item);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("materialChecked", materialChecked);
        result.put("materialFixed", materialFixed);
        result.put("finishedChecked", finishedChecked);
        result.put("finishedFixed", finishedFixed);
        result.put("fixes", fixes);
        return result;
    }

    @Override
    @Transactional
    public void transfer(String itemType, Long batchId, Long fromWarehouseId,
                         Long toWarehouseId, String reason) {
        String type = itemType == null ? "" : itemType.trim().toUpperCase();
        boolean material = InventoryConstants.ITEM_MATERIAL.equals(type);
        if (!material && !InventoryConstants.ITEM_FINISHED.equals(type)) {
            throw new BusinessException("库存类型不正确");
        }
        if (fromWarehouseId.equals(toWarehouseId)) {
            throw new BusinessException("原仓库和目标仓库不能相同");
        }
        requireWarehouse(fromWarehouseId);
        requireWarehouse(toWarehouseId);
        Inventory source = inventoryMapper.selectByWarehouseForUpdate(
                fromWarehouseId, type, batchId);
        if (source == null) {
            throw new BusinessException("原仓库没有该批次库存");
        }
        BigDecimal quantity = source.getAvailableQuantity();
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("该批次暂无可移库数量");
        }
        Inventory target = inventoryMapper.selectOne(new LambdaQueryWrapper<Inventory>()
                .eq(Inventory::getWarehouseId, toWarehouseId)
                .eq(Inventory::getItemType, type)
                .eq(Inventory::getBatchId, batchId)
                .last("LIMIT 1"));
        if (target != null) {
            throw new BusinessException("目标仓库已有该批次库存，不能重复移库");
        }

        String transferNo = "TR-" + sequenceService.today() + "-"
                + sequenceService.next("INVENTORY_TRANSFER");
        recordTransaction(fromWarehouseId, type,
                material ? source.getMaterialId() : null,
                material ? null : source.getSkuId(),
                batchId, InventoryConstants.INVENTORY_TRANSFER_OUT,
                InventoryConstants.DIRECTION_OUT, quantity, quantity, BigDecimal.ZERO,
                transferNo, "移库转出：" + reason.trim(),
                idempotencyKey(InventoryConstants.INVENTORY_TRANSFER_OUT,
                        transferNo, batchId, InventoryConstants.DIRECTION_OUT));
        recordTransaction(toWarehouseId, type,
                material ? source.getMaterialId() : null,
                material ? null : source.getSkuId(),
                batchId, InventoryConstants.INVENTORY_TRANSFER_IN,
                InventoryConstants.DIRECTION_IN, quantity, BigDecimal.ZERO, quantity,
                transferNo, "移库转入：" + reason.trim(),
                idempotencyKey(InventoryConstants.INVENTORY_TRANSFER_IN,
                        transferNo, batchId, InventoryConstants.DIRECTION_IN));

        source.setWarehouseId(toWarehouseId);
        inventoryMapper.updateById(source);

        if (!material) {
            FinishedBatch batch = finishedBatchMapper.selectForUpdate(batchId);
            if (batch != null) {
                batch.setWarehouseId(toWarehouseId);
                finishedBatchMapper.updateById(batch);
            }
        }
    }

    @Override
    @Transactional
    public InventoryVO materialInbound(Long materialBatchId, Long warehouseId) {
        MaterialBatch batch = materialBatchMapper.selectForUpdate(materialBatchId);
        if (batch == null) {
            throw new BusinessException("原材料批次不存在");
        }
        if (!ProcurementStatus.QUALIFIED.equals(batch.getInspectionStatus())) {
            throw new BusinessException("只有质检合格的批次可以入库");
        }
        Warehouse warehouse = requireWarehouse(warehouseId);
        if (findInventory(InventoryConstants.ITEM_MATERIAL, batch.getId()) != null) {
            throw new BusinessException("该原材料批次已入库");
        }

        BigDecimal issued = sumIssued(batch.getId());
        BigDecimal quantity = batch.getQuantity().subtract(issued);
        if (quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("该批次已无可入库数量");
        }

        Inventory inventory = new Inventory();
        inventory.setWarehouseId(warehouseId);
        inventory.setItemType(InventoryConstants.ITEM_MATERIAL);
        inventory.setMaterialId(batch.getMaterialId());
        inventory.setBatchId(batch.getId());
        inventory.setQuantity(quantity);
        inventory.setAvailableQuantity(quantity);
        inventoryMapper.insert(inventory);

        batch.setInspectionStatus(ProcurementStatus.STOCKED);
        batch.setAvailableQuantity(quantity);
        materialBatchMapper.updateById(batch);

        recordTransaction(warehouseId, InventoryConstants.ITEM_MATERIAL,
                batch.getMaterialId(), null, batch.getId(),
                InventoryConstants.MATERIAL_INBOUND, InventoryConstants.DIRECTION_IN,
                quantity, BigDecimal.ZERO, quantity, null, "原材料质检合格入库",
                idempotencyKey(InventoryConstants.MATERIAL_INBOUND, null,
                        batch.getId(), InventoryConstants.DIRECTION_IN));

        return toVO(inventory, warehouse, batch, null,
                materialMapper.selectById(batch.getMaterialId()), null, null);
    }

    @Override
    @Transactional
    public InventoryVO finishedInbound(Long finishedBatchId, Long warehouseId) {
        FinishedBatch batch = finishedBatchMapper.selectForUpdate(finishedBatchId);
        if (batch == null) {
            throw new BusinessException("成品批次不存在");
        }
        if (!ProductionStatus.BATCH_PENDING_INBOUND.equals(batch.getStatus())) {
            throw new BusinessException("只有待入库的成品批次可以入库");
        }
        Warehouse warehouse = requireWarehouse(warehouseId);
        if (findInventory(InventoryConstants.ITEM_FINISHED, batch.getId()) != null) {
            throw new BusinessException("该成品批次已入库");
        }

        Inventory inventory = new Inventory();
        inventory.setWarehouseId(warehouseId);
        inventory.setItemType(InventoryConstants.ITEM_FINISHED);
        inventory.setSkuId(batch.getSkuId());
        inventory.setBatchId(batch.getId());
        inventory.setQuantity(batch.getQuantity());
        inventory.setAvailableQuantity(batch.getQuantity());
        inventoryMapper.insert(inventory);

        batch.setStatus(ProductionStatus.BATCH_AVAILABLE);
        batch.setWarehouseId(warehouseId);
        finishedBatchMapper.updateById(batch);

        recordTransaction(warehouseId, InventoryConstants.ITEM_FINISHED,
                null, batch.getSkuId(), batch.getId(),
                InventoryConstants.FINISHED_INBOUND, InventoryConstants.DIRECTION_IN,
                batch.getQuantity(), BigDecimal.ZERO, batch.getQuantity(),
                batch.getWorkOrderId() == null ? null : "WO#" + batch.getWorkOrderId(),
                "成品批次入库",
                idempotencyKey(InventoryConstants.FINISHED_INBOUND,
                        "FB#" + batch.getId(), batch.getId(), InventoryConstants.DIRECTION_IN));

        ProductSku sku = skuMapper.selectById(batch.getSkuId());
        return toVO(inventory, warehouse, null, batch, null, sku,
                sku == null ? null : productMapper.selectById(sku.getProductId()));
    }

    @Override
    @Transactional
    public void issueMaterial(Long materialBatchId, BigDecimal quantity,
                              String businessNo, String remark) {
        Inventory inventory = inventoryMapper.selectMaterialForUpdate(materialBatchId, quantity);
        if (inventory == null) {
            throw new BusinessException("原材料库存不足，请先完成合格入库");
        }
        BigDecimal before = inventory.getAvailableQuantity();
        BigDecimal after = before.subtract(quantity);
        inventory.setQuantity(inventory.getQuantity().subtract(quantity));
        inventory.setAvailableQuantity(after);
        inventoryMapper.updateById(inventory);

        MaterialBatch batch = materialBatchMapper.selectForUpdate(materialBatchId);
        if (batch != null) {
            batch.setAvailableQuantity(after);
            if (after.compareTo(BigDecimal.ZERO) == 0) {
                batch.setInspectionStatus(ProcurementStatus.DEPLETED);
            }
            materialBatchMapper.updateById(batch);
        }

        recordTransaction(inventory.getWarehouseId(), InventoryConstants.ITEM_MATERIAL,
                inventory.getMaterialId(), null, materialBatchId,
                InventoryConstants.MATERIAL_ISSUE, InventoryConstants.DIRECTION_OUT,
                quantity, before, after, businessNo, remark,
                idempotencyKey(InventoryConstants.MATERIAL_ISSUE, businessNo,
                        materialBatchId, InventoryConstants.DIRECTION_OUT));
    }

    @Override
    @Transactional
    public void returnMaterial(Long materialBatchId, BigDecimal quantity,
                               String businessNo, String remark) {
        Inventory inventory = inventoryMapper.selectMaterialByBatchForUpdate(materialBatchId);
        if (inventory == null) {
            throw new BusinessException("原材料库存记录不存在，无法退料");
        }
        BigDecimal before = inventory.getAvailableQuantity();
        BigDecimal after = before.add(quantity);
        inventory.setQuantity(inventory.getQuantity().add(quantity));
        inventory.setAvailableQuantity(after);
        inventoryMapper.updateById(inventory);

        MaterialBatch batch = materialBatchMapper.selectForUpdate(materialBatchId);
        if (batch != null) {
            batch.setAvailableQuantity(after);
            if (ProcurementStatus.DEPLETED.equals(batch.getInspectionStatus())) {
                batch.setInspectionStatus(ProcurementStatus.STOCKED);
            }
            materialBatchMapper.updateById(batch);
        }

        recordTransaction(inventory.getWarehouseId(), InventoryConstants.ITEM_MATERIAL,
                inventory.getMaterialId(), null, materialBatchId,
                InventoryConstants.MATERIAL_RETURN, InventoryConstants.DIRECTION_IN,
                quantity, before, after, businessNo, remark,
                idempotencyKey(InventoryConstants.MATERIAL_RETURN, businessNo,
                        materialBatchId, InventoryConstants.DIRECTION_IN)
                        + ":" + after.stripTrailingZeros().toPlainString());
    }

    @Override
    @Transactional
    public void adjust(String itemType, Long batchId, BigDecimal targetQuantity, String reason) {
        boolean material = InventoryConstants.ITEM_MATERIAL.equals(itemType);
        if (!material && !InventoryConstants.ITEM_FINISHED.equals(itemType)) {
            throw new BusinessException("库存类型不正确");
        }
        Inventory inventory = material
                ? inventoryMapper.selectMaterialByBatchForUpdate(batchId)
                : inventoryMapper.selectFinishedByBatchForUpdate(batchId);
        if (inventory == null) {
            throw new BusinessException("库存记录不存在");
        }
        BigDecimal before = inventory.getAvailableQuantity();
        BigDecimal delta = targetQuantity.subtract(before);
        if (delta.compareTo(BigDecimal.ZERO) == 0) {
            throw new BusinessException("调整数量与当前可用数量相同");
        }
        inventory.setAvailableQuantity(targetQuantity);
        inventory.setQuantity(inventory.getQuantity().add(delta));
        inventoryMapper.updateById(inventory);

        if (material) {
            MaterialBatch batch = materialBatchMapper.selectForUpdate(batchId);
            if (batch != null) {
                batch.setAvailableQuantity(targetQuantity);
                if (targetQuantity.compareTo(BigDecimal.ZERO) == 0) {
                    batch.setInspectionStatus(ProcurementStatus.DEPLETED);
                } else if (ProcurementStatus.DEPLETED.equals(batch.getInspectionStatus())) {
                    batch.setInspectionStatus(ProcurementStatus.STOCKED);
                }
                materialBatchMapper.updateById(batch);
            }
        } else {
            FinishedBatch batch = finishedBatchMapper.selectForUpdate(batchId);
            if (batch != null) {
                if (targetQuantity.compareTo(BigDecimal.ZERO) == 0) {
                    batch.setStatus(ProductionStatus.BATCH_DEPLETED);
                } else if (ProductionStatus.BATCH_DEPLETED.equals(batch.getStatus())) {
                    batch.setStatus(ProductionStatus.BATCH_AVAILABLE);
                }
                finishedBatchMapper.updateById(batch);
            }
        }

        recordTransaction(inventory.getWarehouseId(), itemType,
                material ? inventory.getMaterialId() : null,
                material ? null : inventory.getSkuId(),
                batchId, InventoryConstants.INVENTORY_ADJUST,
                delta.compareTo(BigDecimal.ZERO) > 0
                        ? InventoryConstants.DIRECTION_IN : InventoryConstants.DIRECTION_OUT,
                delta.abs(), before, targetQuantity, "库存调整",
                "库存调整：" + reason.trim());
    }

    @Override
    @Transactional
    public void returnFinished(Long finishedBatchId, BigDecimal quantity,
                               String businessNo, String remark) {
        returnFinishedInternal(finishedBatchId, quantity, businessNo, remark,
                InventoryConstants.SALES_RETURN, "成品库存记录不存在，无法撤销发货");
    }

    @Override
    @Transactional
    public void returnFinishedAfterSales(Long finishedBatchId, BigDecimal quantity,
                                         String businessNo, String remark) {
        returnFinishedInternal(finishedBatchId, quantity, businessNo, remark,
                InventoryConstants.SALES_RETURN_IN, "成品库存记录不存在，无法售后退货入库");
    }

    private void returnFinishedInternal(Long finishedBatchId, BigDecimal quantity,
                                        String businessNo, String remark,
                                        String businessType, String missingMessage) {
        Inventory inventory = inventoryMapper.selectFinishedByBatchForUpdate(finishedBatchId);
        if (inventory == null) {
            throw new BusinessException(missingMessage);
        }
        BigDecimal before = inventory.getAvailableQuantity();
        BigDecimal after = before.add(quantity);
        inventory.setQuantity(inventory.getQuantity().add(quantity));
        inventory.setAvailableQuantity(after);
        inventoryMapper.updateById(inventory);

        FinishedBatch batch = finishedBatchMapper.selectForUpdate(finishedBatchId);
        if (batch != null) {
            if (ProductionStatus.BATCH_DEPLETED.equals(batch.getStatus())) {
                batch.setStatus(ProductionStatus.BATCH_AVAILABLE);
            }
            finishedBatchMapper.updateById(batch);
        }

        recordTransaction(inventory.getWarehouseId(), InventoryConstants.ITEM_FINISHED,
                null, inventory.getSkuId(), finishedBatchId,
                businessType, InventoryConstants.DIRECTION_IN,
                quantity, before, after, businessNo, remark,
                idempotencyKey(businessType, businessNo,
                        finishedBatchId, InventoryConstants.DIRECTION_IN));
    }

    @Override
    @Transactional
    public void recordQuarantine(Long finishedBatchId, Long warehouseId, BigDecimal quantity,
                                 String businessNo, String remark) {
        FinishedBatch batch = finishedBatchMapper.selectById(finishedBatchId);
        if (batch == null) {
            throw new BusinessException("成品批次不存在");
        }
        Inventory inventory = inventoryMapper.selectFinishedByBatchForUpdate(finishedBatchId);
        Long resolvedWarehouseId = warehouseId != null
                ? warehouseId
                : (inventory != null ? inventory.getWarehouseId() : batch.getWarehouseId());
        if (resolvedWarehouseId == null) {
            throw new BusinessException("请选择退回仓库");
        }
        // 隔离/维修/报废只记录审计流水，不恢复可用库存
        BigDecimal before = inventory == null ? BigDecimal.ZERO : inventory.getAvailableQuantity();
        recordTransaction(resolvedWarehouseId, InventoryConstants.ITEM_FINISHED,
                null, batch.getSkuId(), finishedBatchId,
                InventoryConstants.QUARANTINE, InventoryConstants.DIRECTION_IN,
                quantity, before, before, businessNo, remark,
                idempotencyKey(InventoryConstants.QUARANTINE, businessNo,
                        finishedBatchId, InventoryConstants.DIRECTION_IN));
    }

    @Override
    @Transactional
    public void salesOutbound(Long finishedBatchId, BigDecimal quantity,
                              String businessNo, String remark) {
        Inventory inventory = inventoryMapper.selectFinishedForUpdate(finishedBatchId, quantity);
        if (inventory == null) {
            throw new BusinessException("成品库存不足，无法发货");
        }
        BigDecimal before = inventory.getAvailableQuantity();
        BigDecimal after = before.subtract(quantity);
        inventory.setQuantity(inventory.getQuantity().subtract(quantity));
        inventory.setAvailableQuantity(after);
        inventoryMapper.updateById(inventory);

        FinishedBatch batch = finishedBatchMapper.selectForUpdate(finishedBatchId);
        if (batch != null && after.compareTo(BigDecimal.ZERO) == 0) {
            batch.setStatus(ProductionStatus.BATCH_DEPLETED);
            finishedBatchMapper.updateById(batch);
        }

        recordTransaction(inventory.getWarehouseId(), InventoryConstants.ITEM_FINISHED,
                null, inventory.getSkuId(), finishedBatchId,
                InventoryConstants.SALES_OUTBOUND, InventoryConstants.DIRECTION_OUT,
                quantity, before, after, businessNo, remark,
                idempotencyKey(InventoryConstants.SALES_OUTBOUND, businessNo,
                        finishedBatchId, InventoryConstants.DIRECTION_OUT));
    }

    private void recordTransaction(Long warehouseId, String itemType, Long materialId,
                                   Long skuId, Long batchId, String businessType,
                                   String direction, BigDecimal quantity,
                                   BigDecimal before, BigDecimal after,
                                   String businessNo, String remark) {
        recordTransaction(warehouseId, itemType, materialId, skuId, batchId, businessType,
                direction, quantity, before, after, businessNo, remark, null);
    }

    private void recordTransaction(Long warehouseId, String itemType, Long materialId,
                                   Long skuId, Long batchId, String businessType,
                                   String direction, BigDecimal quantity,
                                   BigDecimal before, BigDecimal after,
                                   String businessNo, String remark,
                                   String idempotencyKey) {
        InventoryTransaction transaction = new InventoryTransaction();
        transaction.setTransactionNo(generateTransactionNo());
        transaction.setWarehouseId(warehouseId);
        transaction.setItemType(itemType);
        transaction.setMaterialId(materialId);
        transaction.setSkuId(skuId);
        transaction.setBatchId(batchId);
        transaction.setBusinessType(businessType);
        transaction.setDirection(direction);
        transaction.setQuantity(quantity);
        transaction.setBeforeQuantity(before);
        transaction.setAfterQuantity(after);
        transaction.setBusinessNo(businessNo == null ? "" : businessNo);
        transaction.setIdempotencyKey(idempotencyKey);
        transaction.setOperatorId(currentUserProvider.getUserId());
        transaction.setRemark(remark == null ? "" : remark);
        try {
            transactionMapper.insert(transaction);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("重复的库存操作，已阻止");
        }
    }

    private String idempotencyKey(String businessType, String businessNo,
                                  Long batchId, String direction) {
        return businessType + ":" + (StringUtils.hasText(businessNo) ? businessNo : "NA")
                + ":" + batchId + ":" + direction;
    }

    private Inventory findInventory(String itemType, Long batchId) {
        return inventoryMapper.selectOne(new LambdaQueryWrapper<Inventory>()
                .eq(Inventory::getItemType, itemType)
                .eq(Inventory::getBatchId, batchId)
                .last("LIMIT 1"));
    }

    private Warehouse requireWarehouse(Long warehouseId) {
        Warehouse warehouse = warehouseMapper.selectById(warehouseId);
        if (warehouse == null || warehouse.getStatus() == null || warehouse.getStatus() != 1) {
            throw new BusinessException("仓库不存在或已停用");
        }
        return warehouse;
    }

    private BigDecimal sumIssued(Long materialBatchId) {
        return issueItemMapper.selectList(new LambdaQueryWrapper<MaterialIssueItem>()
                        .eq(MaterialIssueItem::getMaterialBatchId, materialBatchId))
                .stream().map(MaterialIssueItem::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private InventoryVO toVO(Inventory inventory, Warehouse warehouse,
                             MaterialBatch materialBatch, FinishedBatch finishedBatch,
                             Material material, ProductSku sku, Product product) {
        String unit = materialBatch != null ? materialBatch.getUnit() : "件";
        return InventoryVO.builder()
                .id(inventory.getId())
                .warehouseId(inventory.getWarehouseId())
                .warehouseName(warehouse == null ? null : warehouse.getName())
                .itemType(inventory.getItemType())
                .materialId(inventory.getMaterialId())
                .materialCode(material == null ? null : material.getMaterialCode())
                .materialName(material == null ? null : material.getName())
                .skuId(inventory.getSkuId())
                .skuCode(sku == null ? null : sku.getSkuCode())
                .productName(product == null ? null : product.getName())
                .batchId(inventory.getBatchId())
                .batchNo(materialBatch != null ? materialBatch.getBatchNo()
                        : (finishedBatch == null ? null : finishedBatch.getBatchNo()))
                .quantity(inventory.getQuantity())
                .availableQuantity(inventory.getAvailableQuantity())
                .unit(unit)
                .updatedAt(inventory.getUpdatedAt())
                .build();
    }

    private Page<InventoryVO> emptyPage(Integer page, Integer size) {
        Page<InventoryVO> empty = new Page<>(page, size, 0);
        empty.setRecords(Collections.emptyList());
        return empty;
    }

    private Map<Long, Warehouse> loadWarehouses(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return warehouseMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(Warehouse::getId, warehouse -> warehouse));
    }

    private Map<Long, MaterialBatch> loadMaterialBatches(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return materialBatchMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(MaterialBatch::getId, batch -> batch));
    }

    private Map<Long, FinishedBatch> loadFinishedBatches(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return finishedBatchMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(FinishedBatch::getId, batch -> batch));
    }

    private Map<Long, Material> loadMaterials(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return materialMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(Material::getId, material -> material));
    }

    private Map<Long, ProductSku> loadSkus(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return skuMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(ProductSku::getId, sku -> sku));
    }

    private Map<Long, Product> loadProducts(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return productMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(Product::getId, product -> product));
    }

    private String generateTransactionNo() {
        return "IT-" + sequenceService.today() + "-"
                + sequenceService.next("INVENTORY_TRANSACTION");
    }
}