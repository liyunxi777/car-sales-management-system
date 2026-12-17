package com.carsales.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 定时任务开关：跟进到期提醒（FR-3.6 / FR-11.4）与导出文件到期清理（FR-10.9）。
 *
 * <p>任务方法写在各自 Service 实现内并标注 {@code @Scheduled}，cron 均可在
 * {@code application.yml} 中覆盖。本期为单店单实例部署；若扩展为多实例，
 * 需额外引入分布式锁或改为单实例调度，避免重复推送/重复清理。</p>
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {

    /**
     * 定时任务线程池。
     *
     * <p>不显式声明时 Spring 退回单线程调度器，两个任务会互相阻塞；
     * 这里固定 2 个线程（跟进提醒 / 导出清理各占一条），并优雅停机时等待在途任务。</p>
     */
    @Bean
    public ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("car-sales-schedule-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(20);
        return scheduler;
    }
}
