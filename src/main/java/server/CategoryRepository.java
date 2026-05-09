package server;

import common.Category;
import jakarta.persistence.EntityManager;
import server.entity.CategoryEntity;

import java.util.List;

public class CategoryRepository {

    public List<Category> getAll() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery(
                    "SELECT new common.Category(c.id, c.name) FROM CategoryEntity c ORDER BY c.name",
                    Category.class
            ).getResultList();
        }
    }

    public int addCategory(String name) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CategoryEntity cat = new CategoryEntity(name);
            em.persist(cat);
            em.getTransaction().commit();
            return cat.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }
}
