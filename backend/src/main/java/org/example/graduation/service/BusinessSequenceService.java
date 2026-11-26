package org.example.graduation.service;

import lombok.RequiredArgsConstructor;
import org.example.graduation.common.BusinessException;
import org.example.graduation.mapper.SysSequenceMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 统一业务单号取号。调用方必须处于事务中，保证递增和读取 LAST_INSERT_ID 使用同一连接。
 */
@Service
@RequiredArgsConstructor
public class BusinessSequenceService {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd");

    private final SysSequenceMapper sysSequenceMapper;

    public String next(String seqKey) {
        String dateKey = LocalDate.now().format(DATE_FORMAT);
        sysSequenceMapper.increment(seqKey, dateKey);
        Long value = sysSequenceMapper.lastInsertId();
        if (value == null || value < 1) {
            throw new BusinessException("生成业务单号失败");
        }
        return String.format("%03d", value);
    }

    public String today() {
        return LocalDate.now().format(DATE_FORMAT);
    }
}