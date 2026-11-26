package org.example.graduation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.example.graduation.common.BusinessException;
import org.example.graduation.common.ProductionStatus;
import org.example.graduation.common.SalesStatus;
import org.example.graduation.dto.AfterSalesCreateDTO;
import org.example.graduation.dto.AfterSalesDispositionDTO;
import org.example.graduation.dto.AfterSalesItemDTO;
import org.example.graduation.dto.AfterSalesProcessDTO;
import org.example.graduation.dto.SalesOrderItemDTO;
import org.example.graduation.dto.SalesOrderSaveDTO;
import org.example.graduation.dto.ShipmentCreateDTO;
import org.example.graduation.dto.ShipmentItemDTO;
import org.example.graduation.entity.AfterSalesItem;
import org.example.graduation.entity.AfterSalesRecord;
import org.example.graduation.entity.FinishedBatch;
import org.example.graduation.entity.Product;
import org.example.graduation.entity.ProductSku;
import org.example.graduation.entity.SalesOrder;
import org.example.graduation.entity.SalesOrderItem;
import org.example.graduation.entity.Shipment;
import org.example.graduation.entity.ShipmentItem;
import org.example.graduation.entity.Warehouse;
import org.example.graduation.mapper.AfterSalesItemMapper;
import org.example.graduation.mapper.AfterSalesRecordMapper;
import org.example.graduation.mapper.FinishedBatchMapper;
import org.example.graduation.mapper.ProductMapper;
import org.example.graduation.mapper.ProductSkuMapper;
import org.example.graduation.mapper.SalesOrderItemMapper;
import org.example.graduation.mapper.SalesOrderMapper;
import org.example.graduation.mapper.ShipmentItemMapper;
import org.example.graduation.mapper.ShipmentMapper;
import org.example.graduation.mapper.WarehouseMapper;
import org.example.graduation.security.CurrentUserProvider;
import org.example.graduation.service.InventoryService;
import org.example.graduation.service.SalesService;
import org.example.graduation.vo.AfterSalesItemVO;
import org.example.graduation.vo.AfterSalesVO;
import org.example.graduation.vo.SalesOrderItemVO;
import org.example.graduation.vo.SalesOrderVO;
import org.example.graduation.vo.ShipmentItemVO;
import org.example.graduation.vo.ShipmentVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SalesServiceImpl implements SalesService {

    private static final Set<String> AFTER_TYPES = Set.of(
            SalesStatus.TYPE_RETURN, SalesStatus.TYPE_EXCHANGE,
            SalesStatus.TYPE_REPAIR, SalesStatus.TYPE_CONSULT);
    private static final Set<String> AFTER_STATUSES = Set.of(
            SalesStatus.AFTER_PENDING, SalesStatus.AFTER_PROCESSING,
            SalesStatus.AFTER_PENDING_ACCEPTANCE, SalesStatus.AFTER_COMPLETED,
            SalesStatus.AFTER_CLOSED);
    private static final Set<String> AFTER_DISPOSITIONS = Set.of(
            SalesStatus.DISPOSITION_RESTOCK, SalesStatus.DISPOSITION_REPAIR,
            SalesStatus.DISPOSITION_QUARANTINE, SalesStatus.DISPOSITION_SCRAP);
    private static final Map<String, Set<String>> AFTER_STATUS_TRANSITIONS = Map.of(
            SalesStatus.AFTER_PENDING, Set.of(SalesStatus.AFTER_PROCESSING),
            SalesStatus.AFTER_PROCESSING, Set.of(SalesStatus.AFTER_PENDING_ACCEPTANCE),
            SalesStatus.AFTER_PENDING_ACCEPTANCE,
            Set.of(SalesStatus.AFTER_COMPLETED, SalesStatus.AFTER_CLOSED));

    private final SalesOrderMapper orderMapper;
    private final SalesOrderItemMapper orderItemMapper;
    private final ShipmentMapper shipmentMapper;
    private final ShipmentItemMapper shipmentItemMapper;
    private final AfterSalesRecordMapper afterSalesMapper;
    private final AfterSalesItemMapper afterSalesItemMapper;
    private final FinishedBatchMapper finishedBatchMapper;
    private final WarehouseMapper warehouseMapper;
    private final ProductSkuMapper skuMapper;
    private final ProductMapper productMapper;
    private final InventoryService inventoryService;
    private final CurrentUserProvider currentUserProvider;

    @Override
    public Page<SalesOrderVO> listOrders(Integer page, Integer size,
                                         String keyword, String status) {
        List<String> statuses = parseStatuses(status);
        Page<SalesOrder> orderPage = orderMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<SalesOrder>()
                        .like(StringUtils.hasText(keyword), SalesOrder::getOrderNo, keyword)
                        .in(!statuses.isEmpty(), SalesOrder::getStatus, statuses)
                        .orderByDesc(SalesOrder::getCreatedAt));
        List<SalesOrder> records = orderPage.getRecords();
        Map<Long, List<SalesOrderItem>> itemsByOrder = loadOrderItems(
                records.stream().map(SalesOrder::getId).toList());
        Map<Long, ProductSku> skus = loadSkus(itemsByOrder.values().stream()
                .flatMap(List::stream).map(SalesOrderItem::getSkuId).toList());
        Map<Long, Product> products = loadProducts(skus.values().stream()
                .map(ProductSku::getProductId).toList());

        List<SalesOrderVO> vos = records.stream()
                .map(order -> toOrderVO(order,
                        itemsByOrder.getOrDefault(order.getId(), List.of()),
                        skus, products, false))
                .toList();
        Page<SalesOrderVO> result = new Page<>(
                orderPage.getCurrent(), orderPage.getSize(), orderPage.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    public SalesOrderVO orderDetail(Long id) {
        SalesOrder order = requireOrder(id);
        List<SalesOrderItem> items = loadOrderItems(List.of(id))
                .getOrDefault(id, List.of());
        Map<Long, ProductSku> skus = loadSkus(
                items.stream().map(SalesOrderItem::getSkuId).toList());
        Map<Long, Product> products = loadProducts(skus.values().stream()
                .map(ProductSku::getProductId).toList());
        return toOrderVO(order, items, skus, products, true);
    }

    @Override
    @Transactional
    public SalesOrderVO createOrder(SalesOrderSaveDTO dto) {
        validateOrderItems(dto.getItems());

        SalesOrder order = new SalesOrder();
        order.setOrderNo(generateOrderNo());
        order.setCustomerName(dto.getCustomerName());
        order.setOrderDate(dto.getOrderDate());
        order.setStatus(SalesStatus.ORDER_PENDING_SHIPMENT);
        order.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        order.setCreatedBy(currentUserProvider.getUserId());
        orderMapper.insert(order);

        for (SalesOrderItemDTO dtoItem : dto.getItems()) {
            SalesOrderItem item = new SalesOrderItem();
            item.setOrderId(order.getId());
            item.setSkuId(dtoItem.getSkuId());
            item.setQuantity(dtoItem.getQuantity());
            item.setUnitPrice(dtoItem.getUnitPrice());
            item.setShippedQuantity(BigDecimal.ZERO);
            item.setRemark(dtoItem.getRemark() == null ? "" : dtoItem.getRemark());
            orderItemMapper.insert(item);
        }
        return orderDetail(order.getId());
    }

    @Override
    @Transactional
    public SalesOrderVO updateOrder(Long id, SalesOrderSaveDTO dto) {
        SalesOrder order = requireOrder(id);
        if (!SalesStatus.ORDER_PENDING_SHIPMENT.equals(order.getStatus())) {
            throw new BusinessException("只有待发货状态的销售订单可以编辑");
        }
        Long activeShipments = shipmentMapper.selectCount(new LambdaQueryWrapper<Shipment>()
                .eq(Shipment::getOrderId, id)
                .eq(Shipment::getStatus, SalesStatus.SHIPMENT_SHIPPED));
        if (activeShipments != null && activeShipments > 0) {
            throw new BusinessException("订单已有发货记录，不能编辑");
        }
        validateOrderItems(dto.getItems());

        order.setCustomerName(dto.getCustomerName());
        order.setOrderDate(dto.getOrderDate());
        order.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        orderMapper.updateById(order);

        orderItemMapper.delete(new LambdaQueryWrapper<SalesOrderItem>()
                .eq(SalesOrderItem::getOrderId, id));
        for (SalesOrderItemDTO dtoItem : dto.getItems()) {
            SalesOrderItem item = new SalesOrderItem();
            item.setOrderId(id);
            item.setSkuId(dtoItem.getSkuId());
            item.setQuantity(dtoItem.getQuantity());
            item.setUnitPrice(dtoItem.getUnitPrice());
            item.setShippedQuantity(BigDecimal.ZERO);
            item.setRemark(dtoItem.getRemark() == null ? "" : dtoItem.getRemark());
            orderItemMapper.insert(item);
        }
        return orderDetail(id);
    }

    private void validateOrderItems(List<SalesOrderItemDTO> items) {
        if (items == null || items.isEmpty()) {
            throw new BusinessException("请至少添加一条订单明细");
        }
        Set<Long> seenSkus = new HashSet<>();
        for (SalesOrderItemDTO item : items) {
            ProductSku sku = skuMapper.selectById(item.getSkuId());
            if (sku == null || sku.getStatus() == null || sku.getStatus() != 1) {
                throw new BusinessException("SKU不存在或已停用");
            }
            if (!seenSkus.add(item.getSkuId())) {
                throw new BusinessException("同一SKU不能重复添加，请合并数量");
            }
        }
    }

    @Override
    public void cancelOrder(Long id) {
        SalesOrder order = requireOrder(id);
        if (!SalesStatus.ORDER_PENDING_SHIPMENT.equals(order.getStatus())) {
            throw new BusinessException("只有待发货状态的销售订单可以取消");
        }
        Long shipmentCount = shipmentMapper.selectCount(
                new LambdaQueryWrapper<Shipment>().eq(Shipment::getOrderId, id));
        if (shipmentCount != null && shipmentCount > 0) {
            throw new BusinessException("订单已有发货记录，不能取消");
        }
        order.setStatus(SalesStatus.ORDER_CANCELLED);
        order.setCancelledBy(currentUserProvider.getUserId());
        order.setCancelledAt(LocalDateTime.now());
        orderMapper.updateById(order);
    }

    @Override
    @Transactional
    public SalesOrderVO completeOrder(Long id) {
        SalesOrder order = requireOrder(id);
        if (!SalesStatus.ORDER_SHIPPED.equals(order.getStatus())) {
            throw new BusinessException("只有已发货的销售订单可以确认完成");
        }
        order.setStatus(SalesStatus.ORDER_COMPLETED);
        orderMapper.updateById(order);
        return orderDetail(id);
    }

    @Override
    @Transactional
    public ShipmentVO createShipment(Long orderId, ShipmentCreateDTO dto) {
        SalesOrder order = orderMapper.selectForUpdate(orderId);
        if (order == null) {
            throw new BusinessException("销售订单不存在");
        }
        if (!SalesStatus.ORDER_PENDING_SHIPMENT.equals(order.getStatus())
                && !SalesStatus.ORDER_PARTIAL_SHIPPED.equals(order.getStatus())) {
            throw new BusinessException("当前订单状态不能发货");
        }
        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new BusinessException("请至少添加一条发货明细");
        }

        List<SalesOrderItem> orderItems = orderItemMapper.selectByOrderIdForUpdate(orderId);
        Map<Long, SalesOrderItem> itemBySku = orderItems.stream()
                .collect(Collectors.toMap(SalesOrderItem::getSkuId, item -> item));

        Shipment shipment = new Shipment();
        shipment.setShipmentNo(generateShipmentNo());
        shipment.setOrderId(orderId);
        shipment.setShipmentDate(dto.getShipmentDate());
        shipment.setLogisticsNo(dto.getLogisticsNo() == null ? "" : dto.getLogisticsNo());
        shipment.setOperator(dto.getOperator() == null ? "" : dto.getOperator());
        shipment.setStatus(SalesStatus.SHIPMENT_SHIPPED);
        shipment.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        shipment.setCreatedBy(currentUserProvider.getUserId());
        shipmentMapper.insert(shipment);

        for (ShipmentItemDTO dtoItem : dto.getItems()) {
            FinishedBatch batch = finishedBatchMapper.selectById(dtoItem.getFinishedBatchId());
            if (batch == null || !ProductionStatus.BATCH_AVAILABLE.equals(batch.getStatus())) {
                throw new BusinessException("成品批次不存在或不在可售库存状态");
            }
            SalesOrderItem orderItem = itemBySku.get(batch.getSkuId());
            if (orderItem == null) {
                throw new BusinessException("发货批次SKU不在销售订单中");
            }
            BigDecimal remaining = orderItem.getQuantity()
                    .subtract(orderItem.getShippedQuantity() == null
                            ? BigDecimal.ZERO : orderItem.getShippedQuantity());
            if (dtoItem.getQuantity().compareTo(remaining) > 0) {
                throw new BusinessException("发货数量不能超过订单剩余待发数量");
            }

            int updated = orderItemMapper.increaseShippedQuantity(
                    orderItem.getId(), dtoItem.getQuantity());
            if (updated == 0) {
                throw new BusinessException("发货数量不能超过订单剩余待发数量");
            }

            inventoryService.salesOutbound(batch.getId(), dtoItem.getQuantity(),
                    shipment.getShipmentNo(), "销售发货");

            ShipmentItem item = new ShipmentItem();
            item.setShipmentId(shipment.getId());
            item.setFinishedBatchId(batch.getId());
            item.setSkuId(batch.getSkuId());
            item.setQuantity(dtoItem.getQuantity());
            item.setRemark(dtoItem.getRemark() == null ? "" : dtoItem.getRemark());
            shipmentItemMapper.insert(item);
        }

        List<SalesOrderItem> refreshed = orderItemMapper.selectByOrderIdForUpdate(orderId);
        boolean allShipped = refreshed.stream().allMatch(item ->
                item.getShippedQuantity().compareTo(item.getQuantity()) >= 0);
        order.setStatus(allShipped
                ? SalesStatus.ORDER_SHIPPED : SalesStatus.ORDER_PARTIAL_SHIPPED);
        orderMapper.updateById(order);

        return toShipmentVO(shipment, order, null);
    }

    @Override
    @Transactional
    public ShipmentVO cancelShipment(Long id, String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new BusinessException("请填写撤销原因");
        }
        if (reason.trim().length() > 200) {
            throw new BusinessException("撤销原因不能超过200个字符");
        }
        Shipment shipment = shipmentMapper.selectForUpdate(id);
        if (shipment == null) {
            throw new BusinessException("发货单不存在");
        }
        if (!SalesStatus.SHIPMENT_SHIPPED.equals(shipment.getStatus())) {
            throw new BusinessException("该发货单已撤销");
        }
        Long afterSalesCount = afterSalesMapper.selectCount(new LambdaQueryWrapper<AfterSalesRecord>()
                .eq(AfterSalesRecord::getShipmentId, id));
        if (afterSalesCount != null && afterSalesCount > 0) {
            throw new BusinessException("该发货单已有售后记录，不能撤销");
        }
        SalesOrder order = orderMapper.selectForUpdate(shipment.getOrderId());
        if (order == null) {
            throw new BusinessException("销售订单不存在");
        }
        if (SalesStatus.ORDER_COMPLETED.equals(order.getStatus())) {
            throw new BusinessException("订单已完成，不能撤销发货");
        }
        Map<Long, SalesOrderItem> orderItemBySku = orderItemMapper
                .selectByOrderIdForUpdate(order.getId()).stream()
                .collect(Collectors.toMap(SalesOrderItem::getSkuId, item -> item));
        List<ShipmentItem> items = shipmentItemMapper.selectList(
                new LambdaQueryWrapper<ShipmentItem>()
                        .eq(ShipmentItem::getShipmentId, id));
        for (ShipmentItem item : items) {
            SalesOrderItem orderItem = orderItemBySku.get(item.getSkuId());
            if (orderItem == null) {
                throw new BusinessException("发货明细对应的销售订单明细不存在");
            }
            int updated = orderItemMapper.decreaseShippedQuantity(
                    orderItem.getId(), item.getQuantity());
            if (updated == 0) {
                throw new BusinessException("发货数量回滚失败，数据可能不一致");
            }
            inventoryService.returnFinished(item.getFinishedBatchId(), item.getQuantity(),
                    shipment.getShipmentNo(), "发货撤销：" + reason.trim());
        }

        List<SalesOrderItem> refreshed = orderItemMapper.selectByOrderIdForUpdate(order.getId());
        boolean noneShipped = refreshed.stream().allMatch(item ->
                item.getShippedQuantity() == null
                        || item.getShippedQuantity().compareTo(BigDecimal.ZERO) == 0);
        order.setStatus(noneShipped
                ? SalesStatus.ORDER_PENDING_SHIPMENT : SalesStatus.ORDER_PARTIAL_SHIPPED);
        orderMapper.updateById(order);

        shipment.setStatus(SalesStatus.SHIPMENT_CANCELLED);
        shipment.setCancelReason(reason.trim());
        shipment.setCancelledBy(currentUserProvider.getUserId());
        shipment.setCancelledAt(LocalDateTime.now());
        shipmentMapper.updateById(shipment);
        return toShipmentVO(shipment, order, null);
    }

    @Override
    public Page<ShipmentVO> listShipments(Integer page, Integer size, String keyword) {
        Page<Shipment> shipmentPage = shipmentMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<Shipment>()
                        .like(StringUtils.hasText(keyword), Shipment::getShipmentNo, keyword)
                        .orderByDesc(Shipment::getCreatedAt));
        List<Shipment> records = shipmentPage.getRecords();
        Map<Long, SalesOrder> orders = loadOrders(
                records.stream().map(Shipment::getOrderId).toList());
        List<ShipmentVO> vos = records.stream()
                .map(item -> toShipmentVO(item, orders.get(item.getOrderId()), null))
                .toList();
        Page<ShipmentVO> result = new Page<>(
                shipmentPage.getCurrent(), shipmentPage.getSize(), shipmentPage.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    public Page<AfterSalesVO> listAfterSales(Integer page, Integer size,
                                             String keyword, String status) {
        List<String> statuses = parseStatuses(status);
        Page<AfterSalesRecord> recordPage = afterSalesMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<AfterSalesRecord>()
                        .like(StringUtils.hasText(keyword), AfterSalesRecord::getRecordNo, keyword)
                        .in(!statuses.isEmpty(), AfterSalesRecord::getStatus, statuses)
                        .orderByDesc(AfterSalesRecord::getCreatedAt));
        List<AfterSalesRecord> records = recordPage.getRecords();
        Map<Long, SalesOrder> orders = loadOrders(
                records.stream().map(AfterSalesRecord::getSalesOrderId).toList());
        Map<Long, Shipment> shipments = loadShipments(
                records.stream().map(AfterSalesRecord::getShipmentId).toList());
        Map<Long, FinishedBatch> batches = loadFinishedBatches(
                records.stream().map(AfterSalesRecord::getFinishedBatchId).toList());
        List<AfterSalesVO> vos = records.stream()
                .map(item -> toAfterSalesVO(item,
                        orders.get(item.getSalesOrderId()),
                        shipments.get(item.getShipmentId()),
                        batches.get(item.getFinishedBatchId())))
                .toList();
        Page<AfterSalesVO> result = new Page<>(
                recordPage.getCurrent(), recordPage.getSize(), recordPage.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    @Transactional
    public AfterSalesVO createAfterSales(AfterSalesCreateDTO dto) {
        String type = dto.getType() == null ? "" : dto.getType().toUpperCase();
        if (!AFTER_TYPES.contains(type)) {
            throw new BusinessException("售后类型不合法");
        }
        SalesOrder order = requireOrder(dto.getSalesOrderId());
        if (dto.getShipmentId() == null) {
            throw new BusinessException("请选择发货单");
        }
        Shipment shipment = shipmentMapper.selectById(dto.getShipmentId());
        if (shipment == null || !order.getId().equals(shipment.getOrderId())) {
            throw new BusinessException("发货单不属于该销售订单");
        }
        if (!SalesStatus.SHIPMENT_SHIPPED.equals(shipment.getStatus())) {
            throw new BusinessException("只有已发货的发货单可以创建售后");
        }

        List<AfterSalesItemDTO> itemDtos = dto.getItems() == null ? List.of() : dto.getItems();
        boolean isReturn = SalesStatus.TYPE_RETURN.equals(type);
        if (isReturn && itemDtos.isEmpty()) {
            throw new BusinessException("退货售后必须选择退货批次");
        }

        List<ShipmentItem> shipmentItems = shipmentItemMapper.selectList(
                new LambdaQueryWrapper<ShipmentItem>()
                        .eq(ShipmentItem::getShipmentId, shipment.getId()));
        Map<Long, ShipmentItem> shipmentItemById = shipmentItems.stream()
                .collect(Collectors.toMap(ShipmentItem::getId, item -> item));
        Map<Long, BigDecimal> shippedByBatch = new HashMap<>();
        for (ShipmentItem shipmentItem : shipmentItems) {
            shippedByBatch.merge(shipmentItem.getFinishedBatchId(),
                    shipmentItem.getQuantity(), BigDecimal::add);
        }

        Map<Long, AfterSalesItemDTO> grouped = new LinkedHashMap<>();
        for (AfterSalesItemDTO itemDto : itemDtos) {
            if (itemDto == null || itemDto.getShipmentItemId() == null
                    || itemDto.getFinishedBatchId() == null || itemDto.getQuantity() == null
                    || itemDto.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("售后明细参数不完整");
            }
            ShipmentItem shipmentItem = shipmentItemById.get(itemDto.getShipmentItemId());
            if (shipmentItem == null
                    || !shipmentItem.getFinishedBatchId().equals(itemDto.getFinishedBatchId())) {
                throw new BusinessException("售后批次不在该发货单明细中");
            }
            grouped.merge(itemDto.getFinishedBatchId(), itemDto, (a, b) -> {
                a.setQuantity(a.getQuantity().add(b.getQuantity()));
                return a;
            });
        }

        Map<Long, BigDecimal> returnedByBatch = loadReturnedQuantities(
                shipmentItems.stream().map(ShipmentItem::getId).toList(), grouped.keySet());
        Map<Long, FinishedBatch> batchById = new HashMap<>();
        BigDecimal totalReturn = BigDecimal.ZERO;
        for (Map.Entry<Long, AfterSalesItemDTO> entry : grouped.entrySet()) {
            Long batchId = entry.getKey();
            BigDecimal quantity = entry.getValue().getQuantity();
            BigDecimal shipped = shippedByBatch.getOrDefault(batchId, BigDecimal.ZERO);
            BigDecimal returned = returnedByBatch.getOrDefault(batchId, BigDecimal.ZERO);
            BigDecimal returnable = shipped.subtract(returned);
            if (quantity.compareTo(returnable) > 0) {
                throw new BusinessException("退货数量不能超过可退数量 "
                        + returnable.stripTrailingZeros().toPlainString());
            }
            FinishedBatch batch = finishedBatchMapper.selectById(batchId);
            if (batch == null) {
                throw new BusinessException("成品批次不存在");
            }
            batchById.put(batchId, batch);
            totalReturn = totalReturn.add(quantity);
        }

        Long recordWarehouseId = dto.getWarehouseId();
        if (recordWarehouseId == null) {
            recordWarehouseId = batchById.values().stream()
                    .map(FinishedBatch::getWarehouseId)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);
        }
        if (isReturn && recordWarehouseId == null) {
            throw new BusinessException("退回仓库不能为空，请先完成成品入库");
        }
        if (recordWarehouseId != null && warehouseMapper.selectById(recordWarehouseId) == null) {
            throw new BusinessException("退回仓库不存在");
        }

        Long recordBatchId = dto.getFinishedBatchId();
        if (grouped.size() == 1) {
            recordBatchId = grouped.keySet().iterator().next();
        } else if (grouped.size() > 1) {
            recordBatchId = null;
        }

        AfterSalesRecord record = new AfterSalesRecord();
        record.setRecordNo(generateAfterSalesNo());
        record.setSalesOrderId(order.getId());
        record.setShipmentId(shipment.getId());
        record.setFinishedBatchId(recordBatchId);
        record.setReturnQuantity(totalReturn);
        record.setWarehouseId(recordWarehouseId);
        record.setAcceptedQuantity(BigDecimal.ZERO);
        record.setType(type);
        record.setDescription(dto.getDescription() == null ? "" : dto.getDescription());
        record.setApplyDate(dto.getApplyDate());
        record.setStatus(SalesStatus.AFTER_PENDING);
        record.setConclusion("");
        record.setAcceptanceResult("");
        record.setHandler(dto.getHandler() == null ? "" : dto.getHandler());
        record.setCreatedBy(currentUserProvider.getUserId());
        record.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        afterSalesMapper.insert(record);

        for (Map.Entry<Long, AfterSalesItemDTO> entry : grouped.entrySet()) {
            FinishedBatch batch = batchById.get(entry.getKey());
            AfterSalesItem item = new AfterSalesItem();
            item.setAfterSalesId(record.getId());
            item.setShipmentItemId(entry.getValue().getShipmentItemId());
            item.setFinishedBatchId(entry.getKey());
            item.setQuantity(entry.getValue().getQuantity());
            item.setDisposition("");
            item.setWarehouseId(batch.getWarehouseId() != null
                    ? batch.getWarehouseId() : recordWarehouseId);
            afterSalesItemMapper.insert(item);
        }

        FinishedBatch recordBatch = recordBatchId == null
                ? null : finishedBatchMapper.selectById(recordBatchId);
        Warehouse warehouse = recordWarehouseId == null
                ? null : warehouseMapper.selectById(recordWarehouseId);
        return toAfterSalesVO(record, order, shipment, recordBatch, warehouse);
    }

    @Override
    @Transactional
    public AfterSalesVO cancelAfterSales(Long id, String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new BusinessException("请填写撤销原因");
        }
        if (reason.trim().length() > 200) {
            throw new BusinessException("撤销原因不能超过200个字符");
        }
        AfterSalesRecord record = afterSalesMapper.selectById(id);
        if (record == null) {
            throw new BusinessException("售后记录不存在");
        }
        if (SalesStatus.AFTER_CANCELLED.equals(record.getStatus())) {
            throw new BusinessException("该售后记录已撤销");
        }
        if (!SalesStatus.AFTER_PENDING.equals(record.getStatus())
                && !SalesStatus.AFTER_PROCESSING.equals(record.getStatus())) {
            throw new BusinessException("当前状态的售后记录不能撤销");
        }
        record.setStatus(SalesStatus.AFTER_CANCELLED);
        record.setCancelReason(reason.trim());
        record.setCancelledBy(currentUserProvider.getUserId());
        record.setCancelledAt(LocalDateTime.now());
        afterSalesMapper.updateById(record);
        return toAfterSalesVO(record,
                orderMapper.selectById(record.getSalesOrderId()),
                record.getShipmentId() == null ? null
                        : shipmentMapper.selectById(record.getShipmentId()),
                record.getFinishedBatchId() == null ? null
                        : finishedBatchMapper.selectById(record.getFinishedBatchId()));
    }

    @Override
    @Transactional
    public AfterSalesVO processAfterSales(Long id, AfterSalesProcessDTO dto) {
        AfterSalesRecord record = afterSalesMapper.selectById(id);
        if (record == null) {
            throw new BusinessException("售后记录不存在");
        }
        if (SalesStatus.AFTER_CANCELLED.equals(record.getStatus())) {
            throw new BusinessException("已撤销的售后记录不能处理");
        }
        String target = dto.getStatus() == null ? "" : dto.getStatus().toUpperCase();
        if (!AFTER_STATUSES.contains(target)) {
            throw new BusinessException("售后状态不合法");
        }
        Set<String> allowed = AFTER_STATUS_TRANSITIONS.getOrDefault(record.getStatus(), Set.of());
        if (!allowed.contains(target)) {
            throw new BusinessException("不允许从 " + record.getStatus() + " 变更为 " + target);
        }

        if (SalesStatus.AFTER_COMPLETED.equals(target)
                || SalesStatus.AFTER_CLOSED.equals(target)) {
            if (!StringUtils.hasText(dto.getAcceptanceResult())) {
                throw new BusinessException("完成前必须填写验收结果");
            }
            List<AfterSalesItem> items = afterSalesItemMapper.selectList(
                    new LambdaQueryWrapper<AfterSalesItem>()
                            .eq(AfterSalesItem::getAfterSalesId, id));
            Set<Long> itemIds = items.stream()
                    .map(AfterSalesItem::getId)
                    .collect(Collectors.toSet());
            Map<Long, String> dispositionById = new HashMap<>();
            if (dto.getItems() != null) {
                for (AfterSalesDispositionDTO itemDto : dto.getItems()) {
                    if (itemDto == null || itemDto.getId() == null) {
                        throw new BusinessException("售后处置参数不完整");
                    }
                    if (!itemIds.contains(itemDto.getId())) {
                        throw new BusinessException("售后明细不属于该售后单");
                    }
                    dispositionById.put(itemDto.getId(),
                            itemDto.getDisposition() == null
                                    ? "" : itemDto.getDisposition().toUpperCase());
                }
            }

            BigDecimal accepted = BigDecimal.ZERO;
            for (AfterSalesItem item : items) {
                String disposition = dispositionById.get(item.getId());
                if (!AFTER_DISPOSITIONS.contains(disposition)) {
                    throw new BusinessException("请为所有售后明细选择处置方式");
                }
                if (SalesStatus.DISPOSITION_RESTOCK.equals(disposition)) {
                    inventoryService.returnFinishedAfterSales(item.getFinishedBatchId(),
                            item.getQuantity(), record.getRecordNo(), "售后退货入库");
                    accepted = accepted.add(item.getQuantity());
                } else {
                    inventoryService.recordQuarantine(item.getFinishedBatchId(),
                            item.getWarehouseId(), item.getQuantity(), record.getRecordNo(),
                            "售后" + disposition + "，不恢复可用库存");
                }
                item.setDisposition(disposition);
                afterSalesItemMapper.updateById(item);
            }
            record.setAcceptedQuantity(accepted);
        }

        record.setStatus(target);
        record.setConclusion(dto.getConclusion() == null
                ? record.getConclusion() : dto.getConclusion());
        record.setAcceptanceResult(dto.getAcceptanceResult() == null
                ? record.getAcceptanceResult() : dto.getAcceptanceResult());
        record.setHandler(dto.getHandler() == null ? record.getHandler() : dto.getHandler());
        record.setRemark(dto.getRemark() == null ? record.getRemark() : dto.getRemark());
        afterSalesMapper.updateById(record);

        return toAfterSalesVO(record,
                orderMapper.selectById(record.getSalesOrderId()),
                record.getShipmentId() == null ? null
                        : shipmentMapper.selectById(record.getShipmentId()),
                record.getFinishedBatchId() == null ? null
                        : finishedBatchMapper.selectById(record.getFinishedBatchId()),
                record.getWarehouseId() == null ? null
                        : warehouseMapper.selectById(record.getWarehouseId()));
    }

    // ==========================================================
    // 装配
    // ==========================================================

    private SalesOrderVO toOrderVO(SalesOrder order, List<SalesOrderItem> items,
                                   Map<Long, ProductSku> skus, Map<Long, Product> products,
                                   boolean withItems) {
        BigDecimal total = items.stream()
                .map(item -> item.getUnitPrice() == null
                        ? BigDecimal.ZERO
                        : item.getUnitPrice().multiply(item.getQuantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<SalesOrderItemVO> itemVOs = withItems ? items.stream().map(item -> {
            ProductSku sku = skus.get(item.getSkuId());
            Product product = sku == null ? null : products.get(sku.getProductId());
            BigDecimal shipped = item.getShippedQuantity() == null
                    ? BigDecimal.ZERO : item.getShippedQuantity();
            return SalesOrderItemVO.builder()
                    .id(item.getId())
                    .skuId(item.getSkuId())
                    .skuCode(sku == null ? null : sku.getSkuCode())
                    .productName(product == null ? null : product.getName())
                    .quantity(item.getQuantity())
                    .unitPrice(item.getUnitPrice())
                    .shippedQuantity(shipped)
                    .remainingQuantity(item.getQuantity().subtract(shipped))
                    .remark(item.getRemark())
                    .build();
        }).toList() : null;

        return SalesOrderVO.builder()
                .id(order.getId())
                .orderNo(order.getOrderNo())
                .customerName(order.getCustomerName())
                .orderDate(order.getOrderDate())
                .status(order.getStatus())
                .remark(order.getRemark())
                .createdAt(order.getCreatedAt())
                .itemCount(items.size())
                .totalAmount(total)
                .items(itemVOs)
                .build();
    }

    private ShipmentVO toShipmentVO(Shipment shipment, SalesOrder order,
                                    List<ShipmentItem> ignored) {
        List<ShipmentItem> items = shipmentItemMapper.selectList(
                new LambdaQueryWrapper<ShipmentItem>()
                        .eq(ShipmentItem::getShipmentId, shipment.getId()));
        Map<Long, FinishedBatch> batches = loadFinishedBatches(
                items.stream().map(ShipmentItem::getFinishedBatchId).toList());
        Map<Long, ProductSku> skus = loadSkus(
                items.stream().map(ShipmentItem::getSkuId).toList());
        Map<Long, BigDecimal> returnedByBatch = loadReturnedQuantities(
                items.stream().map(ShipmentItem::getId).toList(),
                items.stream().map(ShipmentItem::getFinishedBatchId).toList());
        List<ShipmentItemVO> itemVOs = items.stream().map(item -> {
            FinishedBatch batch = batches.get(item.getFinishedBatchId());
            ProductSku sku = skus.get(item.getSkuId());
            BigDecimal returned = returnedByBatch.getOrDefault(item.getFinishedBatchId(),
                    BigDecimal.ZERO);
            BigDecimal returnable = item.getQuantity().subtract(returned).max(BigDecimal.ZERO);
            return ShipmentItemVO.builder()
                    .id(item.getId())
                    .finishedBatchId(item.getFinishedBatchId())
                    .batchNo(batch == null ? null : batch.getBatchNo())
                    .skuId(item.getSkuId())
                    .skuCode(sku == null ? null : sku.getSkuCode())
                    .quantity(item.getQuantity())
                    .returnedQuantity(returned)
                    .returnableQuantity(returnable)
                    .remark(item.getRemark())
                    .build();
        }).toList();
        return ShipmentVO.builder()
                .id(shipment.getId())
                .shipmentNo(shipment.getShipmentNo())
                .orderId(shipment.getOrderId())
                .orderNo(order == null ? null : order.getOrderNo())
                .customerName(order == null ? null : order.getCustomerName())
                .shipmentDate(shipment.getShipmentDate())
                .logisticsNo(shipment.getLogisticsNo())
                .operator(shipment.getOperator())
                .status(shipment.getStatus())
                .cancelReason(shipment.getCancelReason())
                .remark(shipment.getRemark())
                .createdAt(shipment.getCreatedAt())
                .items(itemVOs)
                .build();
    }

    private AfterSalesVO toAfterSalesVO(AfterSalesRecord record, SalesOrder order,
                                        Shipment shipment, FinishedBatch batch) {
        Warehouse warehouse = record.getWarehouseId() == null
                ? null : warehouseMapper.selectById(record.getWarehouseId());
        return toAfterSalesVO(record, order, shipment, batch, warehouse);
    }

    private AfterSalesVO toAfterSalesVO(AfterSalesRecord record, SalesOrder order,
                                        Shipment shipment, FinishedBatch batch,
                                        Warehouse warehouse) {
        List<AfterSalesItem> items = afterSalesItemMapper.selectList(
                new LambdaQueryWrapper<AfterSalesItem>()
                        .eq(AfterSalesItem::getAfterSalesId, record.getId())
                        .orderByAsc(AfterSalesItem::getId));
        Map<Long, FinishedBatch> itemBatches = loadFinishedBatches(
                items.stream().map(AfterSalesItem::getFinishedBatchId).toList());
        List<AfterSalesItemVO> itemVOs = items.stream().map(item -> {
            FinishedBatch itemBatch = itemBatches.get(item.getFinishedBatchId());
            return AfterSalesItemVO.builder()
                    .id(item.getId())
                    .shipmentItemId(item.getShipmentItemId())
                    .finishedBatchId(item.getFinishedBatchId())
                    .finishedBatchNo(itemBatch == null ? null : itemBatch.getBatchNo())
                    .quantity(item.getQuantity())
                    .disposition(item.getDisposition())
                    .warehouseId(item.getWarehouseId())
                    .build();
        }).toList();

        return AfterSalesVO.builder()
                .id(record.getId())
                .recordNo(record.getRecordNo())
                .salesOrderId(record.getSalesOrderId())
                .orderNo(order == null ? null : order.getOrderNo())
                .shipmentId(record.getShipmentId())
                .shipmentNo(shipment == null ? null : shipment.getShipmentNo())
                .finishedBatchId(record.getFinishedBatchId())
                .finishedBatchNo(batch == null ? null : batch.getBatchNo())
                .returnQuantity(record.getReturnQuantity())
                .warehouseId(record.getWarehouseId())
                .warehouseName(warehouse == null ? null : warehouse.getName())
                .acceptedQuantity(record.getAcceptedQuantity())
                .type(record.getType())
                .description(record.getDescription())
                .applyDate(record.getApplyDate())
                .status(record.getStatus())
                .cancelReason(record.getCancelReason())
                .conclusion(record.getConclusion())
                .acceptanceResult(record.getAcceptanceResult())
                .handler(record.getHandler())
                .createdBy(record.getCreatedBy())
                .remark(record.getRemark())
                .createdAt(record.getCreatedAt())
                .items(itemVOs)
                .build();
    }

    private SalesOrder requireOrder(Long id) {
        SalesOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException("销售订单不存在");
        }
        return order;
    }

    private Map<Long, List<SalesOrderItem>> loadOrderItems(List<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return orderItemMapper.selectList(new LambdaQueryWrapper<SalesOrderItem>()
                        .in(SalesOrderItem::getOrderId, orderIds)
                        .orderByAsc(SalesOrderItem::getId))
                .stream().collect(Collectors.groupingBy(SalesOrderItem::getOrderId));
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

    private Map<Long, SalesOrder> loadOrders(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return orderMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(SalesOrder::getId, order -> order));
    }

    private Map<Long, Shipment> loadShipments(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return shipmentMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(Shipment::getId, shipment -> shipment));
    }

    private Map<Long, FinishedBatch> loadFinishedBatches(List<Long> ids) {
        List<Long> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        return finishedBatchMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(FinishedBatch::getId, batch -> batch));
    }

    /**
     * 汇总当前发货单明细已被售后占用的退货数量（排除已撤销售后）。
     */
    private Map<Long, BigDecimal> loadReturnedQuantities(Collection<Long> shipmentItemIds,
                                                         Collection<Long> batchIds) {
        List<Long> distinctItems = shipmentItemIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<Long> distinctBatches = batchIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (distinctItems.isEmpty() || distinctBatches.isEmpty()) {
            return Collections.emptyMap();
        }
        List<AfterSalesItem> items = afterSalesItemMapper.selectList(
                new LambdaQueryWrapper<AfterSalesItem>()
                        .in(AfterSalesItem::getShipmentItemId, distinctItems)
                        .in(AfterSalesItem::getFinishedBatchId, distinctBatches));
        if (items.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> recordIds = items.stream()
                .map(AfterSalesItem::getAfterSalesId)
                .distinct()
                .toList();
        Set<Long> cancelledIds = new HashSet<>();
        for (AfterSalesRecord record : afterSalesMapper.selectBatchIds(recordIds)) {
            if (SalesStatus.AFTER_CANCELLED.equals(record.getStatus())) {
                cancelledIds.add(record.getId());
            }
        }
        Map<Long, BigDecimal> result = new HashMap<>();
        for (AfterSalesItem item : items) {
            if (cancelledIds.contains(item.getAfterSalesId())) {
                continue;
            }
            result.merge(item.getFinishedBatchId(), item.getQuantity(), BigDecimal::add);
        }
        return result;
    }

    /**
     * 支持 status=PENDING_SHIPMENT,PARTIAL_SHIPPED 这类逗号分隔的多状态筛选，
     * 同时保持原有单状态查询兼容。
     */
    private List<String> parseStatuses(String status) {
        if (!StringUtils.hasText(status)) {
            return List.of();
        }
        return Arrays.stream(status.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .toList();
    }

    private String generateOrderNo() {
        String prefix = "SO-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        Long count = orderMapper.selectCount(new LambdaQueryWrapper<SalesOrder>()
                .likeRight(SalesOrder::getOrderNo, prefix));
        return prefix + String.format("%03d", (count == null ? 0 : count) + 1);
    }

    private String generateShipmentNo() {
        String prefix = "SH-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        Long count = shipmentMapper.selectCount(new LambdaQueryWrapper<Shipment>()
                .likeRight(Shipment::getShipmentNo, prefix));
        return prefix + String.format("%03d", (count == null ? 0 : count) + 1);
    }

    private String generateAfterSalesNo() {
        String prefix = "AS-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        Long count = afterSalesMapper.selectCount(new LambdaQueryWrapper<AfterSalesRecord>()
                .likeRight(AfterSalesRecord::getRecordNo, prefix));
        return prefix + String.format("%03d", (count == null ? 0 : count) + 1);
    }
}