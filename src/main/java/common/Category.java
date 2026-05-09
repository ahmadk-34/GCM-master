package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * DTO for POI categories (extensible).
 */
public class Category implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private final int id;
    private final String name;

    public Category(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId()      { return id; }
    public String getName() { return name; }

    @Override
    public String toString() { return name; }
}
