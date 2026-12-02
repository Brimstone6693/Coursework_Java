package ru.agenthub.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import ru.agenthub.util.Format;

/** Заказ: покупка доступа к агенту или подписка. */
public class Order {

    private int id;
    private int buyerId;
    private String buyerName;
    private int agentId;
    private String agentTitle;
    private Enums.OrderType orderType = Enums.OrderType.ONE_TIME;
    private BigDecimal amount = BigDecimal.ZERO;
    private Enums.OrderStatus status = Enums.OrderStatus.CREATED;
    private String paymentId;
    private LocalDateTime paidAt;
    private LocalDateTime accessGrantedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private boolean reviewed;
    private Integer reviewId;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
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

    public Enums.OrderType getOrderType() {
        return orderType;
    }

    public void setOrderType(Enums.OrderType orderType) {
        this.orderType = orderType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public Enums.OrderStatus getStatus() {
        return status;
    }

    public void setStatus(Enums.OrderStatus status) {
        this.status = status;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(String paymentId) {
        this.paymentId = paymentId;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public void setPaidAt(LocalDateTime paidAt) {
        this.paidAt = paidAt;
    }

    public LocalDateTime getAccessGrantedAt() {
        return accessGrantedAt;
    }

    public void setAccessGrantedAt(LocalDateTime accessGrantedAt) {
        this.accessGrantedAt = accessGrantedAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isReviewed() {
        return reviewed;
    }

    public void setReviewed(boolean reviewed) {
        this.reviewed = reviewed;
    }

    public Integer getReviewId() {
        return reviewId;
    }

    public void setReviewId(Integer reviewId) {
        this.reviewId = reviewId;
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
            case ACTIVE:
            case COMPLETED:
                return "badge badge--green";
            case AWAITING_PAYMENT:
            case PAID:
                return "badge badge--amber";
            case REFUNDED:
                return "badge badge--red";
            default:
                return "badge badge--gray";
        }
    }

    public String getTypeLabel() {
        return orderType == null ? "" : orderType.label();
    }

    public String getAmountLabel() {
        return Format.money(amount);
    }

    public String getCreatedAtText() {
        return Format.date(createdAt);
    }

    public String getExpiresAtText() {
        return expiresAt == null ? null : Format.date(expiresAt);
    }

    /** Отзыв можно оставить только по завершённому заказу и один раз. */
    public boolean isCanReview() {
        return status == Enums.OrderStatus.COMPLETED && !reviewed;
    }

    public boolean isActive() {
        return status == Enums.OrderStatus.ACTIVE;
    }

    public boolean isAwaitingPayment() {
        return status == Enums.OrderStatus.AWAITING_PAYMENT
                || status == Enums.OrderStatus.CREATED;
    }
}
