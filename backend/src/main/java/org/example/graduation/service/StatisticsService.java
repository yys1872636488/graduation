package org.example.graduation.service;

import org.example.graduation.vo.DashboardTodoVO;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface StatisticsService {

    Map<String, Object> overview();

    Map<String, Object> quality(LocalDate startDate, LocalDate endDate);

    List<DashboardTodoVO> todos();
}