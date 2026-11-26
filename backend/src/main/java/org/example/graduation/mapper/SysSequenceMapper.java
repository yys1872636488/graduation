package org.example.graduation.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 业务单号序列。
 *
 * <p>取号必须在同一个事务/数据库连接中完成：
 * 先用 {@link #increment(String, String)} 原子递增，再调用 {@link #lastInsertId()}。
 * {@code LAST_INSERT_ID(expr)} 会把当前连接的最后插入 ID 设置为递增后的值，
 * 因此不要在没有事务的情况下把两个调用拆到不同连接。</p>
 */
public interface SysSequenceMapper {

    @Insert("INSERT INTO sys_sequence (seq_key, seq_date, current_value) " +
            "VALUES (#{seqKey}, #{seqDate}, LAST_INSERT_ID(1)) " +
            "ON DUPLICATE KEY UPDATE current_value = LAST_INSERT_ID(current_value + 1)")
    int increment(@Param("seqKey") String seqKey, @Param("seqDate") String seqDate);

    @Select("SELECT LAST_INSERT_ID()")
    Long lastInsertId();
}