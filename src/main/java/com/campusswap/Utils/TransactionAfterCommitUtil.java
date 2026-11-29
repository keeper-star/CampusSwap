package com.campusswap.utils;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public class TransactionAfterCommitUtil {
    /**
     * 在事务提交后执行指定操作；如果当前没有活跃事务则直接执行
     * @param action
     */
    public static void afterCommit(Runnable action) {
        // 检查当前是否有活跃事务
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        // 注册事务同步器，用于在事务提交后执行指定操作
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}