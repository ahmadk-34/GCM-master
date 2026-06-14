package server;

import common.Customer;
import common.InputValidation;
import jakarta.persistence.EntityManager;
import server.entity.CustomerEntity;
import server.entity.UserEntity;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Customer registration and profile persistence.
 */
public class CustomerRepository {

    private final UserRepository userRepo = new UserRepository();

    public CustomerEntity findByUserId(int userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery(
                            "SELECT c FROM CustomerEntity c WHERE c.user.id = :userId",
                            CustomerEntity.class)
                    .setParameter("userId", userId)
                    .getResultStream().findFirst().orElse(null);
        }
    }

    public Customer getCustomerByUserId(int userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            CustomerEntity c = em.createQuery(
                            "SELECT c FROM CustomerEntity c JOIN FETCH c.user WHERE c.user.id = :userId",
                            CustomerEntity.class)
                    .setParameter("userId", userId)
                    .getResultStream().findFirst().orElse(null);
            if (c == null) return null;
            return toDTO(c);
        }
    }

    /** Register a new customer (creates user + customer records) */
    public int registerCustomer(String username, String password, String firstName,
                                String lastName, String email, String phone,
                                String paymentTerms) {
        validateContactFields(email, phone, true);

        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();

            UserEntity user = new UserEntity();
            user.setUsername(username);
            user.setPassword(password);
            user.setFirstName(firstName);
            user.setLastName(lastName);
            user.setEmail(email.trim());
            user.setPhone(phone.trim());
            user.setRole("CUSTOMER");
            em.persist(user);

            CustomerEntity customer = new CustomerEntity();
            customer.setUser(user);
            customer.setPaymentTerms(paymentTerms);
            customer.setRegistrationDate(LocalDate.now());
            em.persist(customer);

            em.getTransaction().commit();
            return user.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    private Customer toDTO(CustomerEntity c) {
        UserEntity u = c.getUser();
        return new Customer(
                c.getId(), u.getId(), u.getUsername(), u.getFirstName(), u.getLastName(),
                u.getEmail(), u.getPhone(), c.getPaymentTerms(),
                c.getRegistrationDate().toString()
        );
    }

    /**
     * Ensures a {@code customers} row exists for a CUSTOMER user (e.g. admin-created accounts).
     * Idempotent — safe to call on every customer login.
     */
    public void ensureCustomerRecordForUser(int userId, String paymentTerms) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            UserEntity u = em.find(UserEntity.class, userId);
            if (u == null || !"CUSTOMER".equals(u.getRole())) {
                em.getTransaction().rollback();
                return;
            }
            Long count = em.createQuery(
                            "SELECT COUNT(c) FROM CustomerEntity c WHERE c.user.id = :uid", Long.class)
                    .setParameter("uid", userId)
                    .getSingleResult();
            if (count != null && count > 0) {
                em.getTransaction().rollback();
                return;
            }
            CustomerEntity customer = new CustomerEntity();
            customer.setUser(u);
            customer.setPaymentTerms(paymentTerms != null && !paymentTerms.isBlank()
                    ? paymentTerms.trim() : "Not specified");
            customer.setRegistrationDate(LocalDate.now());
            em.persist(customer);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Customer self-service update (no role change). */
    public Customer updateCustomerProfile(int userId, String firstName, String lastName,
                                           String email, String phone, String paymentTerms) {
        validateContactFields(email, phone, true);

        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            UserEntity u = em.find(UserEntity.class, userId);
            if (u == null) throw new IllegalArgumentException("User not found");
            if (!"CUSTOMER".equals(u.getRole())) {
                throw new IllegalArgumentException("Only customer accounts use this profile update");
            }
            if (firstName != null) u.setFirstName(firstName.trim());
            if (lastName != null) u.setLastName(lastName.trim());
            if (email != null && !email.isBlank()) {
                UserEntity other = userRepo.findByEmail(em, email.trim());
                if (other != null && !Objects.equals(other.getId(), u.getId())) {
                    throw new IllegalArgumentException("That email is already used by another account");
                }
                u.setEmail(email.trim());
            }
            if (phone != null) u.setPhone(phone.trim());

            CustomerEntity c = em.createQuery(
                            "SELECT c FROM CustomerEntity c WHERE c.user.id = :uid",
                            CustomerEntity.class)
                    .setParameter("uid", userId).getResultStream().findFirst().orElse(null);
            if (c != null && paymentTerms != null) {
                c.setPaymentTerms(paymentTerms.trim());
            }
            em.getTransaction().commit();
            return getCustomerByUserId(userId);
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Verify current password and persist new password (plain text, same as registration/login). */
    public void changeCustomerPassword(int userId, String currentPassword, String newPassword) {
        if (newPassword == null || newPassword.isBlank()) {
            throw new IllegalArgumentException("New password is required");
        }
        if (newPassword.length() < 4) {
            throw new IllegalArgumentException("New password must be at least 4 characters");
        }
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            UserEntity u = em.find(UserEntity.class, userId);
            if (u == null) throw new IllegalArgumentException("User not found");
            if (!"CUSTOMER".equals(u.getRole())) {
                throw new IllegalArgumentException("Only customer accounts can change password here");
            }
            String cur = currentPassword != null ? currentPassword : "";
            if (!cur.equals(u.getPassword())) {
                throw new IllegalArgumentException("Current password is incorrect");
            }
            if (cur.equals(newPassword)) {
                throw new IllegalArgumentException("New password must be different from the current one");
            }
            u.setPassword(newPassword);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    private static void validateContactFields(String email, String phone, boolean phoneRequired) {
        String emailErr = InputValidation.validateEmail(email);
        if (emailErr != null) throw new IllegalArgumentException(emailErr);
        String phoneErr = InputValidation.validatePhone(phone, phoneRequired);
        if (phoneErr != null) throw new IllegalArgumentException(phoneErr);
    }
}
