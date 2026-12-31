package com.advayy.backend.dto.response;

import com.advayy.backend.model.HelpGuide;
import com.advayy.backend.model.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HelpCenterResponse {
    private UserRole role;
    private List<HelpGuide> shortcuts;
    private List<HelpGuide> instructions;
    private ChatbotEffortInfo chatbotRoadmap;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ChatbotEffortInfo {
        private boolean enabled;
        private String status;
        private String estimatedTotalEffort;
        private List<ChatbotPhase> phases;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ChatbotPhase {
        private String phase;
        private String estimate;
        private String scope;
    }
}
