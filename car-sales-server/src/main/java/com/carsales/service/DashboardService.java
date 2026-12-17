package com.carsales.service;

import com.carsales.vo.DashboardWorkbenchVO;

/**
 * 首页工作台服务（FR-3.6 / FR-4.3 / 需求 5.x「首页按角色展示统计卡片」）。
 *
 * <p>契约见 {@code docs/api/13-首页工作台-接口契约.md}。</p>
 */
public interface DashboardService {

    /**
     * 聚合当前登录角色的工作台指标。
     *
     * <p>角色由 {@code UserContext} 决定，只填充该角色可见的字段，
     * 其余字段保持 {@code null}（不以 0 冒充）。</p>
     */
    DashboardWorkbenchVO getWorkbench();
}
