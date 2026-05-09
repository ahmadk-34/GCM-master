package server.entity;

import jakarta.persistence.*;

/**
 * Extensible categories for points of interest.
 */
@Entity
@Table(name = "categories")
public class CategoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true)
    private String name;

    protected CategoryEntity() {}

    public CategoryEntity(String name) {
        this.name = name;
    }

    public Integer getId()   { return id; }
    public String getName()  { return name; }

    public void setId(Integer id)   { this.id = id; }
    public void setName(String name){ this.name = name; }
}
