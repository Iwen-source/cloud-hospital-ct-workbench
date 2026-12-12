package com.bababoyi.ctrebuild.medical;

public record RecordTemplate(
    long id,
    String templateName,
    String templateType,
    String content,
    boolean enabled,
    int sortOrder
) {
}
