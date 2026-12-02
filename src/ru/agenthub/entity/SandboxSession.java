package ru.agenthub.entity;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import ru.agenthub.util.Format;

/** Сессия тестирования агента в песочнице. */
public class SandboxSession {

    private int id;
    private int userId;
    private int agentId;
    private String agentTitle;
    private String agentCategory;
    private LocalDateTime startedAt;
    private LocalDateTime expiresAt;
    private Enums.SandboxStatus status = Enums.SandboxStatus.ACTIVE;
    private int requestsCount;
    private int maxRequests = 6;
    private LocalDateTime lastRequestAt;
    private String closedReason;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public int getAgentId() {
        return agentId;
    }

    public void setAgentId(int agentId) {
        this.agentId = agentId;
    }

    public String getAgentTitle() {
        return agentTitle;
    }

    public void setAgentTitle(String agentTitle) {
        this.agentTitle = agentTitle;
    }

    public String getAgentCategory() {
        return agentCategory;
    }

    public void setAgentCategory(String agentCategory) {
        this.agentCategory = agentCategory;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Enums.SandboxStatus getStatus() {
        return status;
    }

    public void setStatus(Enums.SandboxStatus status) {
        this.status = status;
    }

    public int getRequestsCount() {
        return requestsCount;
    }

    public void setRequestsCount(int requestsCount) {
        this.requestsCount = requestsCount;
    }

    public int getMaxRequests() {
        return maxRequests;
    }

    public void setMaxRequests(int maxRequests) {
        this.maxRequests = maxRequests;
    }

    public LocalDateTime getLastRequestAt() {
        return lastRequestAt;
    }

    public void setLastRequestAt(LocalDateTime lastRequestAt) {
        this.lastRequestAt = lastRequestAt;
    }

    public String getClosedReason() {
        return closedReason;
    }

    public void setClosedReason(String closedReason) {
        this.closedReason = closedReason;
    }

    /* ---------- производные значения для страниц ---------- */

    public String getStatusLabel() {
        return status == null ? "" : status.label();
    }

    public String getStatusBadge() {
        if (status == Enums.SandboxStatus.ACTIVE) {
            return "badge badge--green";
        }
        return status == Enums.SandboxStatus.EXPIRED ? "badge badge--amber" : "badge badge--gray";
    }

    public boolean isActive() {
        return status == Enums.SandboxStatus.ACTIVE;
    }

    public int getRequestsLeft() {
        return Math.max(0, maxRequests - requestsCount);
    }

    /** Заполнение полосы лимита запросов, %. */
    public int getProgressPercent() {
        if (maxRequests <= 0) {
            return 100;
        }
        return Math.min(100, requestsCount * 100 / maxRequests);
    }

    public String getRemainingText() {
        return Format.remaining(expiresAt);
    }

    public String getStartedAtText() {
        return Format.time(startedAt);
    }

    public String getExpiresAtText() {
        return Format.time(expiresAt);
    }

    public boolean isLimitReached() {
        return requestsCount >= maxRequests;
    }

    public boolean isTimeExpired() {
        return expiresAt != null && LocalDateTime.now().isAfter(expiresAt);
    }

    public long getRemainingSeconds() {
        if (expiresAt == null) {
            return 0;
        }
        return Math.max(0, ChronoUnit.SECONDS.between(LocalDateTime.now(), expiresAt));
    }

    public String getClosedReasonText() {
        if (closedReason == null) {
            return "";
        }
        switch (closedReason) {
            case "request_limit":
                return "исчерпан лимит запросов";
            case "time_limit":
                return "истекло время сессии";
            case "user_closed":
                return "сессия завершена пользователем";
            default:
                return closedReason;
        }
    }
}
