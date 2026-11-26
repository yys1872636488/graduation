package org.example.graduation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.graduation.entity.MaterialIssue;

public interface MaterialIssueMapper extends BaseMapper<MaterialIssue> {

    @Select("SELECT * FROM material_issue WHERE id = #{id} FOR UPDATE")
    MaterialIssue selectForUpdate(@Param("id") Long id);
}
