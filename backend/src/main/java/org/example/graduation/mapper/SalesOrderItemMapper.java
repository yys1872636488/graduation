package org.example.graduation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.example.graduation.entity.SalesOrderItem;

import java.math.BigDecimal;
import java.util.List;

public interface SalesOrderItemMapper extends BaseMapper<SalesOrderItem> {

    @Select("SELECT * FROM sales_order_item WHERE order_id = #{orderId} ORDER BY id FOR UPDATE")
    List<SalesOrderItem> selectByOrderIdForUpdate(@Param("orderId") Long orderId);

    @Update("UPDATE sales_order_item SET shipped_quantity = shipped_quantity + #{quantity} " +
            "WHERE id = #{id} AND shipped_quantity + #{quantity} <= quantity")
    int increaseShippedQuantity(@Param("id") Long id,
                                @Param("quantity") BigDecimal quantity);

    @Update("UPDATE sales_order_item SET shipped_quantity = shipped_quantity - #{quantity} " +
            "WHERE id = #{id} AND shipped_quantity >= #{quantity}")
    int decreaseShippedQuantity(@Param("id") Long id,
                                @Param("quantity") BigDecimal quantity);
}
