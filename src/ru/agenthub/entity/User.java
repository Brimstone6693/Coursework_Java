package ru.agenthub.entity;

import java.time.LocalDateTime;
import ru.agenthub.util.Format;

/** Пользователь системы: покупатель, продавец или администратор. */
public class User {

    private int id;
    private String email;
    private String passwordHash;
    private Enums.Role role = Enums.Role.BUYER;
    private Enums.VerificationStatus sellerVerificationStatus;
    private String fullName;
    private String phone;
    private String company;
    private String inn;
    private boolean blocked;
    private LocalDateTime createdAt;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Enums.Role getRole() {
        return role;
    }

    public void setRole(Enums.Role role) {
        this.role = role;
    }

    public Enums.VerificationStatus getSellerVerificationStatus() {
        return sellerVerificationStatus;
    }

    public void setSellerVerificationStatus(Enums.VerificationStatus status) {
        this.sellerVerificationStatus = status;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getInn() {
        return inn;
    }

    public void setInn(String inn) {
        this.inn = inn;
    }

    public boolean isBlocked() {
        return blocked;
    }

    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /* ---------- производные значения для страниц ---------- */

    public String getRoleLabel() {
        return role == null ? "" : role.label();
    }

    public String getVerificationLabel() {
        return sellerVerificationStatus == null ? "—" : sellerVerificationStatus.label();
    }

    /** CSS-класс бейджа статуса верификации. */
    public String getVerificationBadge() {
        if (sellerVerificationStatus == null) {
            return "badge badge--gray";
        }
        switch (sellerVerificationStatus) {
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

    public boolean isSeller() {
        return role == Enums.Role.SELLER;
    }

    public boolean isAdmin() {
        return role == Enums.Role.ADMIN;
    }

    public boolean isBuyer() {
        return role == Enums.Role.BUYER;
    }

    public boolean isVerifiedSeller() {
        return isSeller() && sellerVerificationStatus == Enums.VerificationStatus.APPROVED;
    }

    public String getCreatedAtText() {
        return Format.dateTime(createdAt);
    }

    public String getInitials() {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "?";
        }
        String[] parts = fullName.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String second = parts.length > 1 ? parts[1].substring(0, 1) : "";
        return (first + second).toUpperCase();
    }
}
