package ru.agenthub.entity;

import java.time.LocalDateTime;
import ru.agenthub.util.Format;

/** Отзыв об агенте. */
public class Review {

    private int id;
    private int orderId;
    private int buyerId;
    private String buyerName;
    private int agentId;
    private String agentTitle;
    private int rating;
    private String comment;
    private Enums.ReviewStatus status = Enums.ReviewStatus.PENDING;
    private LocalDateTime createdAt;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getOrderId() {
        return orderId;
    }

    public void setOrderId(int orderId) {
        this.orderId = orderId;
    }

    public int getBuyerId() {
        return buyerId;
    }

    public void setBuyerId(int buyerId) {
        this.buyerId = buyerId;
    }

    public String getBuyerName() {
        return buyerName;
    }

    public void setBuyerName(String buyerName) {
        this.buyerName = buyerName;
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

    public int getRating() {
        return rating;
    }

    public void setRating(int rating) {
        this.rating = rating;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public Enums.ReviewStatus getStatus() {
        return status;
    }

    public void setStatus(Enums.ReviewStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /* ---------- производные значения для страниц ---------- */

    public String getStatusLabel() {
        return status == null ? "" : status.label();
    }

    public String getStatusBadge() {
        if (status == null) {
            return "badge badge--gray";
        }
        switch (status) {
            case PUBLISHED:
                return "badge badge--green";
            case REJECTED:
                return "badge badge--red";
            default:
                return "badge badge--amber";
        }
    }

    public String getStars() {
        return Format.stars(rating);
    }

    public String getCreatedAtText() {
        return Format.date(createdAt);
    }

    /** Первая буква имени автора — для аватара в списке отзывов. */
    public String getBuyerInitial() {
        String name = buyerName == null ? "?" : buyerName.trim();
        return name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
    }
}
