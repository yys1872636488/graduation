package org.example.graduation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.example.graduation.common.BusinessException;
import org.example.graduation.entity.SysPermission;
import org.example.graduation.entity.SysRole;
import org.example.graduation.mapper.SysPermissionMapper;
import org.example.graduation.mapper.SysRoleMapper;
import org.example.graduation.service.SysRoleService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SysRoleServiceImpl implements SysRoleService {

    private final SysRoleMapper sysRoleMapper;
    private final SysPermissionMapper sysPermissionMapper;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public List<SysRole> listAll() {
        return sysRoleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId));
    }

    @Override
    public SysRole getById(Long id) {
        SysRole role = sysRoleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        return role;
    }

    @Override
    public List<Long> getPermissionIdsByRoleId(Long roleId) {
        List<SysPermission> perms = sysPermissionMapper.selectByRoleId(roleId);
        return perms.stream().map(SysPermission::getId).toList();
    }

    @Override
    @Transactional
    public void assignPermissions(Long roleId, List<Long> permissionIds) {
        // 保存前自动补齐祖先权限：前端只勾选子菜单/按钮时，父菜单也必须落库，
        // 否则菜单树会丢失整个分组。后端补全可防止其他客户端绕过前端校验。
        List<SysPermission> allPermissions = sysPermissionMapper.selectList(null);
        Map<Long, SysPermission> permissionById = allPermissions.stream()
                .collect(Collectors.toMap(SysPermission::getId, permission -> permission));
        Set<Long> expandedIds = new LinkedHashSet<>();
        if (permissionIds != null) {
            for (Long permissionId : permissionIds) {
                SysPermission current = permissionId == null ? null : permissionById.get(permissionId);
                while (current != null && expandedIds.add(current.getId())) {
                    Long parentId = current.getParentId();
                    current = parentId == null || parentId == 0L ? null : permissionById.get(parentId);
                }
            }
        }

        // 删除旧权限
        jdbcTemplate.update("DELETE FROM sys_role_permission WHERE role_id = ?", roleId);
        // 添加新权限（含自动补齐的祖先）
        for (Long permissionId : expandedIds) {
            jdbcTemplate.update("INSERT INTO sys_role_permission (role_id, permission_id) VALUES (?, ?)",
                    roleId, permissionId);
        }
    }
}