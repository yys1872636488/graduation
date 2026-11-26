package org.example.graduation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.graduation.entity.Inventory;

import java.math.BigDecimal;

public interface InventoryMapper extends BaseMapper<Inventory> {

    @Select("SELECT * FROM inventory WHERE item_type = 'MATERIAL' AND batch_id = #{batchId} " +
            "AND available_quantity >= #{quantity} ORDER BY id LIMIT 1 FOR UPDATE")
    Inventory selectMaterialForUpdate(@Param("batchId") Long batchId,
                                      @Param("quantity") BigDecimal quantity);

    @Select("SELECT * FROM inventory WHERE item_type = 'MATERIAL' AND batch_id = #{batchId} " +
            "ORDER BY id LIMIT 1 FOR UPDATE")
    Inventory selectMaterialByBatchForUpdate(@Param("batchId") Long batchId);

    @Select("SELECT * FROM inventory WHERE item_type = 'FINISHED' AND batch_id = #{batchId} " +
            "AND available_quantity >= #{quantity} ORDER BY id LIMIT 1 FOR UPDATE")
    Inventory selectFinishedForUpdate(@Param("batchId") Long batchId,
                                      @Param("quantity") BigDecimal quantity);

    @Select("SELECT * FROM inventory WHERE item_type = 'FINISHED' AND batch_id = #{batchId} " +
            "ORDER BY id LIMIT 1 FOR UPDATE")
    Inventory selectFinishedByBatchForUpdate(@Param("batchId") Long batchId);

    @Select("SELECT * FROM inventory WHERE warehouse_id = #{warehouseId} " +
            "AND item_type = #{itemType} AND batch_id = #{batchId} LIMIT 1 FOR UPDATE")
    Inventory selectByWarehouseForUpdate(@Param("warehouseId") Long warehouseId,
                                         @Param("itemType") String itemType,
                                         @Param("batchId") Long batchId);
}