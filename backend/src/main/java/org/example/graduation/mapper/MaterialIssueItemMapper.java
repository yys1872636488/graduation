package org.example.graduation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.example.graduation.entity.MaterialIssueItem;

import java.math.BigDecimal;
import java.util.List;

public interface MaterialIssueItemMapper extends BaseMapper<MaterialIssueItem> {

    @Select("SELECT * FROM material_issue_item WHERE issue_id = #{issueId} ORDER BY id FOR UPDATE")
    List<MaterialIssueItem> selectByIssueIdForUpdate(@Param("issueId") Long issueId);

    @Update("UPDATE material_issue_item SET returned_quantity = returned_quantity + #{quantity} " +
            "WHERE id = #{id} AND returned_quantity + #{quantity} <= quantity")
    int increaseReturnedQuantity(@Param("id") Long id,
                                 @Param("quantity") BigDecimal quantity);
}
