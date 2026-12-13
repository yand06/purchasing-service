package com.laawe.purchasing.purchasing.util;

import com.laawe.purchasing.common.dto.LogRequest;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static com.laawe.purchasing.purchasing.constant.AppConstant.SERVICE_NAME;

public class LogRequestBuilderHelper {

    public static LogRequest buildActivityLog(
            String action,
            String username,
            String description
    ) {
        return LogRequest.builder()
                .auditLogIdf(UUID.randomUUID())
                .auditLogServiceName(SERVICE_NAME)
                .auditLogAction(action)
                .auditLogUsername(username)
                .auditLogDescription(description)
                .auditLogChangedAt(LocalDateTime.now())
                .build();
    }

    public static LogRequest buildDataChangeLog(
            String action,
            String tableName,
            UUID recordId,
            Map<String, Object> oldData,
            Map<String, Object> newData,
            String username
    ) {
        return LogRequest.builder()
                .auditLogIdf(UUID.randomUUID())
                .auditLogServiceName(SERVICE_NAME)
                .auditLogAction(action)
                .auditLogTableName(tableName)
                .auditLogRecordIdf(recordId)
                .auditLogOldData(oldData)
                .auditLogNewData(newData)
                .auditLogUsername(username)
                .auditLogChangedAt(LocalDateTime.now())
                .build();
    }
}
