package ch.lazymaple.f4j.repo.testsupport.domain;

import ch.lazymaple.f4j.repo.FluentPersistable;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

/**
 * Test entity implementing {@link FluentPersistable} — the library automatically
 * calls {@link #markPersisted()} after save() and after loading from the database.
 * Maps to the "products" table created by {@code TestDatabaseUtil.createProductsTable()}.
 */
@Table(name = "products")
public class Product implements FluentPersistable<Integer> {

    @Id
    private Integer id;

    private String name;
    private Double price;
    private Integer quantity;
    private String metadata;

    @Transient
    private boolean isNewEntity = true;

    private Product() {}

    public Product(Integer id, String name, Double price, Integer quantity, String metadata, boolean isNewEntity) {
        this.id = id;
        this.name = name;
        this.price = price;
        this.quantity = quantity;
        this.metadata = metadata;
        this.isNewEntity = isNewEntity;
    }

    public Product(Integer id, String name, Double price, Integer quantity) {
        this.id = id;
        this.name = name;
        this.price = price;
        this.quantity = quantity;
        this.isNewEntity = true;
    }

    @Override
    public boolean isNew() {
        return isNewEntity;
    }

    @Override
    public void markPersisted() {
        this.isNewEntity = false;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Double getPrice() {
        return price;
    }

    public void setPrice(Double price) {
        this.price = price;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }
}
