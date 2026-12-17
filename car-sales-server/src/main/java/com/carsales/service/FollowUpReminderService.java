package com.carsales.service;

/**
 * 跟进到期提醒服务（FR-3.6 / FR-11.4 / 需求 5.11.1「跟进到期」）。
 */
public interface FollowUpReminderService {

    /**
     * 扫描下次跟进时间已到期且仍在「跟进中」的客户，
     * 向客户所属销售顾问推送 {@code FOLLOW_UP_DUE} 站内消息。
     *
     * <p>同一次「下次跟进时间」只提醒一次；单条失败不影响其余客户。</p>
     *
     * @return 本次实际落库/推送的消息条数
     */
    int remindDueCustomers();
}
