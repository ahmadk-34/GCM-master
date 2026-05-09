package server;

import common.UserDTO;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import server.entity.UserEntity;

import java.util.Arrays;
import java.util.List;

public class UserRepository {

    public UserEntity findByEmail(EntityManager em, String email) {
        TypedQuery<UserEntity> q = em.createQuery(
                "SELECT u FROM UserEntity u WHERE u.email = :email", UserEntity.class);
        q.setParameter("email", email);
        return q.getResultStream().findFirst().orElse(null);
    }

    public UserEntity findByUsername(EntityManager em, String username) {
        TypedQuery<UserEntity> q = em.createQuery(
                "SELECT u FROM UserEntity u WHERE u.username = :username", UserEntity.class);
        q.setParameter("username", username);
        return q.getResultStream().findFirst().orElse(null);
    }

    public UserEntity findById(EntityManager em, int id) {
        return em.find(UserEntity.class, id);
    }

    /** User ids for employees in the given roles (e.g. COMPANY_MANAGER). */
    public List<Integer> findUserIdsByRoles(String... roles) {
        if (roles == null || roles.length == 0) return List.of();
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery(
                    "SELECT u.id FROM UserEntity u WHERE u.role IN :roles", Integer.class)
                    .setParameter("roles", Arrays.asList(roles))
                    .getResultList();
        }
    }

    public List<UserDTO> getAllUsers() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery(
                    "SELECT new common.UserDTO(u.id, u.username, u.firstName, u.lastName, " +
                            "u.email, u.phone, u.role, u.employeeId) " +
                            "FROM UserEntity u ORDER BY u.id", UserDTO.class
            ).getResultList();
        }
    }

    public UserDTO getUserById(int userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            UserEntity u = em.find(UserEntity.class, userId);
            if (u == null) return null;
            return new UserDTO(u.getId(), u.getUsername(), u.getFirstName(), u.getLastName(),
                    u.getEmail(), u.getPhone(), u.getRole(), u.getEmployeeId());
        }
    }

    public int addUser(String username, String password, String firstName, String lastName,
                       String email, String phone, String role, String employeeId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            UserEntity u = new UserEntity();
            u.setUsername(username);
            u.setPassword(password);
            u.setFirstName(firstName);
            u.setLastName(lastName);
            u.setEmail(email);
            u.setPhone(phone);
            u.setRole(role);
            u.setEmployeeId(employeeId);
            em.persist(u);
            em.getTransaction().commit();
            return u.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void updateUser(int userId, String firstName, String lastName,
                           String email, String phone, String role) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            UserEntity u = em.find(UserEntity.class, userId);
            if (u == null) throw new IllegalArgumentException("User not found: " + userId);
            if (firstName != null) u.setFirstName(firstName);
            if (lastName != null) u.setLastName(lastName);
            if (email != null) u.setEmail(email);
            if (phone != null) u.setPhone(phone);
            if (role != null) u.setRole(role);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }
}
