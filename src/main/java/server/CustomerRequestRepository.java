package server;

import common.CustomerRequestDTO;
import common.ServiceRequestResult;
import jakarta.persistence.EntityManager;
import server.entity.CustomerEntity;
import server.entity.CustomerRequestEntity;
import server.entity.UserEntity;

import java.time.LocalDateTime;
import java.util.List;

public class CustomerRequestRepository {

    public List<CustomerRequestDTO> getByCustomer(int userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<CustomerRequestEntity> list = em.createQuery(
                    "SELECT r FROM CustomerRequestEntity r " +
                            "WHERE r.customer.user.id = :userId ORDER BY r.createdAt DESC",
                    CustomerRequestEntity.class
            ).setParameter("userId", userId).getResultList();
            return list.stream().map(this::toDTO).toList();
        }
    }

    public List<CustomerRequestDTO> getAll() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<CustomerRequestEntity> list = em.createQuery(
                    "SELECT r FROM CustomerRequestEntity r JOIN FETCH r.customer " +
                            "ORDER BY r.createdAt DESC",
                    CustomerRequestEntity.class
            ).getResultList();
            return list.stream().map(this::toDTO).toList();
        }
    }

    /** OPEN = waiting for a human reply (§10). */
    public long countOpenRequests() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            Long n = em.createQuery(
                    "SELECT COUNT(r) FROM CustomerRequestEntity r WHERE r.status = 'OPEN'",
                    Long.class
            ).getSingleResult();
            return n != null ? n : 0L;
        }
    }

    /**
     * §10 — Submit a question/complaint: catalog-backed answer if possible, else keyword bot,
     * else {@code OPEN} for a representative.
     */
    public ServiceRequestResult submitRequestWithResult(int userId, String subject, String message) {
        String fromCatalog = SupportKnowledge.lookup(subject, message);
        if (fromCatalog != null) {
            int id = submitRequest(userId, subject, message, fromCatalog, "BOT_REPLIED");
            return new ServiceRequestResult(id, "BOT_REPLIED", fromCatalog, false);
        }
        String botReply = CustomerSupportBot.evaluateTicket(subject, message);
        if (botReply != null) {
            int id = submitRequest(userId, subject, message, botReply, "BOT_REPLIED");
            return new ServiceRequestResult(id, "BOT_REPLIED", botReply, false);
        }
        String esc = "We could not answer automatically from your message. "
                + "Your request has been forwarded to customer service; an agent will review it.";
        int id = submitRequest(userId, subject, message, esc, "OPEN");
        return new ServiceRequestResult(id, "OPEN", esc, true);
    }

    /** Submit a request with an explicit bot response and status. */
    public int submitRequest(int userId, String subject, String message, String botResponse, String status) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();

            CustomerEntity customer = em.createQuery(
                    "SELECT c FROM CustomerEntity c WHERE c.user.id = :userId",
                    CustomerEntity.class
            ).setParameter("userId", userId).getResultStream().findFirst().orElse(null);
            if (customer == null) throw new IllegalArgumentException("Customer not found for userId: " + userId);

            CustomerRequestEntity req = new CustomerRequestEntity();
            req.setCustomer(customer);
            req.setSubject(subject);
            req.setMessage(message);
            req.setCreatedAt(LocalDateTime.now());
            req.setBotResponse(botResponse);
            req.setStatus(status);
            req.setUpdatedAt(LocalDateTime.now());

            em.persist(req);
            em.getTransaction().commit();
            return req.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Employee responds to a request */
    public void respondToRequest(int requestId, String response, int employeeId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CustomerRequestEntity req = em.find(CustomerRequestEntity.class, requestId);
            if (req == null) throw new IllegalArgumentException("Request not found: " + requestId);
            UserEntity employee = em.find(UserEntity.class, employeeId);

            req.setResponse(response);
            req.setAssignedEmployee(employee);
            req.setStatus("CLOSED");
            req.setUpdatedAt(LocalDateTime.now());

            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    private CustomerRequestDTO toDTO(CustomerRequestEntity r) {
        String customerName = "";
        try {
            UserEntity u = r.getCustomer().getUser();
            customerName = u.getFirstName() + " " + u.getLastName();
        } catch (Exception ignored) {}

        return new CustomerRequestDTO(
                r.getId(), r.getCustomer().getId(), customerName,
                r.getSubject(), r.getMessage(), r.getStatus(),
                r.getResponse(), r.getBotResponse(),
                r.getAssignedEmployee() != null ? r.getAssignedEmployee().getId() : null,
                r.getCreatedAt().toString(),
                r.getUpdatedAt() != null ? r.getUpdatedAt().toString() : null
        );
    }
}
