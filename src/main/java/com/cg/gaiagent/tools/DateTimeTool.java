package com.cg.gaiagent.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class DateTimeTool {

    @Tool(description = "Get the current date and time, optionally specifying a timezone")
    public String getCurrentTime(
            @ToolParam(description = "Timezone, e.g. Asia/Shanghai, America/New_York. Defaults to Asia/Shanghai", required = false)
            String timezone) {
        try {
            ZoneId zoneId;
            if (timezone == null || timezone.isEmpty()) {
                zoneId = ZoneId.of("Asia/Shanghai");
            } else {
                zoneId = ZoneId.of(timezone);
            }
            LocalDateTime now = LocalDateTime.now(zoneId);
            return now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + " (" + zoneId + ")";
        } catch (Exception e) {
            return "Error getting time: " + e.getMessage();
        }
    }
}
