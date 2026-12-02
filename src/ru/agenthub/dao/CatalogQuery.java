package ru.agenthub.dao;

import java.math.BigDecimal;
import ru.agenthub.entity.Enums;

/** Параметры поиска по каталогу (БП-4). */
public class CatalogQuery {

    private String text = "";
    private String category = "";
    private Enums.PriceModel priceModel;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private String sort = "rating";
    private int page = 1;
    private int pageSize = 6;

    public String getText() {
        return text;
    }

    public CatalogQuery setText(String text) {
        this.text = text == null ? "" : text.trim();
        return this;
    }

    public String getCategory() {
        return category;
    }

    public CatalogQuery setCategory(String category) {
        this.category = category == null ? "" : category.trim();
        return this;
    }

    public Enums.PriceModel getPriceModel() {
        return priceModel;
    }

    public CatalogQuery setPriceModel(Enums.PriceModel priceModel) {
        this.priceModel = priceModel;
        return this;
    }

    public BigDecimal getMinPrice() {
        return minPrice;
    }

    public CatalogQuery setMinPrice(BigDecimal minPrice) {
        this.minPrice = minPrice;
        return this;
    }

    public BigDecimal getMaxPrice() {
        return maxPrice;
    }

    public CatalogQuery setMaxPrice(BigDecimal maxPrice) {
        this.maxPrice = maxPrice;
        return this;
    }

    public String getSort() {
        return sort;
    }

    public CatalogQuery setSort(String sort) {
        this.sort = sort == null || sort.isEmpty() ? "rating" : sort;
        return this;
    }

    public int getPage() {
        return page;
    }

    public CatalogQuery setPage(int page) {
        this.page = page < 1 ? 1 : page;
        return this;
    }

    public int getPageSize() {
        return pageSize;
    }

    public CatalogQuery setPageSize(int pageSize) {
        this.pageSize = pageSize < 1 ? 6 : pageSize;
        return this;
    }

    public int getOffset() {
        return (page - 1) * pageSize;
    }
}
