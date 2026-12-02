package ru.agenthub.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import ru.agenthub.util.Format;

/** Карточка ИИ-агента. */
public class Agent {

    private int id;
    private int sellerId;
    private String sellerName;
    private String title;
    private String description;
    private String category;
    private Enums.PriceModel priceModel = Enums.PriceModel.ONE_TIME;
    private BigDecimal price = BigDecimal.ZERO;
    private Enums.ModerationStatus moderationStatus = Enums.ModerationStatus.DRAFT;
    private BigDecimal ratingAvg = BigDecimal.ZERO;
    private int reviewsCount;
    private String moderationComment;
    private boolean published;
    private LocalDateTime createdAt;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getSellerId() {
        return sellerId;
    }

    public void setSellerId(int sellerId) {
        this.sellerId = sellerId;
    }

    public String getSellerName() {
        return sellerName;
    }

    public void setSellerName(String sellerName) {
        this.sellerName = sellerName;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public Enums.PriceModel getPriceModel() {
        return priceModel;
    }

    public void setPriceModel(Enums.PriceModel priceModel) {
        this.priceModel = priceModel;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Enums.ModerationStatus getModerationStatus() {
        return moderationStatus;
    }

    public void setModerationStatus(Enums.ModerationStatus moderationStatus) {
        this.moderationStatus = moderationStatus;
    }

    public BigDecimal getRatingAvg() {
        return ratingAvg;
    }

    public void setRatingAvg(BigDecimal ratingAvg) {
        this.ratingAvg = ratingAvg;
    }

    public int getReviewsCount() {
        return reviewsCount;
    }

    public void setReviewsCount(int reviewsCount) {
        this.reviewsCount = reviewsCount;
    }

    public String getModerationComment() {
        return moderationComment;
    }

    public void setModerationComment(String moderationComment) {
        this.moderationComment = moderationComment;
    }

    public boolean isPublished() {
        return published;
    }

    public void setPublished(boolean published) {
        this.published = published;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /* ---------- производные значения для страниц ---------- */

    public String getModerationLabel() {
        return moderationStatus == null ? "" : moderationStatus.label();
    }

    public String getModerationBadge() {
        if (moderationStatus == null) {
            return "badge badge--gray";
        }
        switch (moderationStatus) {
            case APPROVED:
                return "badge badge--green";
            case PENDING:
                return "badge badge--amber";
            case REJECTED:
                return "badge badge--red";
            default:
                return "badge badge--gray";
        }
    }

    public String getPriceLabel() {
        return Format.money(price);
    }

    public String getPriceUnit() {
        return priceModel == null ? "" : priceModel.unit();
    }

    public String getPriceModelLabel() {
        return priceModel == null ? "" : priceModel.label();
    }

    public String getRatingText() {
        return Format.rating(ratingAvg);
    }

    public String getCreatedAtText() {
        return Format.date(createdAt);
    }

    public boolean isAwaitingModeration() {
        return moderationStatus == Enums.ModerationStatus.PENDING;
    }

    private static final String[] GRADIENTS = {
        "linear-gradient(135deg,#3b82f6,#1d4ed8)",
        "linear-gradient(135deg,#8b5cf6,#6d28d9)",
        "linear-gradient(135deg,#f59e0b,#d97706)",
        "linear-gradient(135deg,#10b981,#047857)",
        "linear-gradient(135deg,#06b6d4,#0e7490)",
        "linear-gradient(135deg,#6366f1,#4338ca)",
        "linear-gradient(135deg,#f43f5e,#be123c)",
        "linear-gradient(135deg,#64748b,#334155)",
    };

    /** Фон «обложки» карточки: цвет выбирается по категории, чтобы каталог был живее. */
    public String getThumbStyle() {
        String key = category == null ? "" : category;
        int index = Math.abs(key.hashCode()) % GRADIENTS.length;
        return "background:" + GRADIENTS[index];
    }

    /** Иконка категории для «обложки». */
    public String getGlyph() {
        if (category == null) {
            return "\uD83E\uDD16";
        }
        switch (category) {
            case "Юристы":
                return "\u2696";
            case "Аналитика":
                return "\uD83D\uDCCA";
            case "Маркетинг":
                return "\u270D";
            case "HR":
                return "\uD83D\uDC64";
            case "Финансы":
                return "\uD83E\uDDFE";
            case "Поддержка":
                return "\uD83C\uDFA7";
            case "Разработка":
                return "\uD83D\uDDC4";
            case "Переводы":
                return "\uD83C\uDF10";
            default:
                return "\uD83E\uDD16";
        }
    }
}
