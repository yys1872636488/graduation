package org.example.graduation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.graduation.entity.Shipment;

public interface ShipmentMapper extends BaseMapper<Shipment> {

    @Select("SELECT * FROM shipment WHERE id = #{id} FOR UPDATE")
    Shipment selectForUpdate(@Param("id") Long id);
}
