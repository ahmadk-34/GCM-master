package server;

import common.Notification;
import jakarta.persistence.EntityManager;
import server.entity.NotificationEntity;
import server.entity.UserEntity;

import java.time.LocalDateTime;
import java.util.List;

public class NotificationRepository {

    public List<Notification> getByUser(int userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<NotificationEntity> list = em.createQuery(
                    "SELECT n FROM NotificationEntity n WHERE n.user.id = :userId ORDER BY n.createdAt DESC",
                    NotificationEntity.class
            ).setParameter("userId", userId).getResultList();

            return list.stream().map(n -> new Notification(
                    n.getId(), n.getUser().getId(), n.getMessage(), n.getType(),
                    n.getIsRead(), n.getCreatedAt().toString(),
                    n.getRefType(), n.getRefId()
            )).toList();
        }
    }

    public void createNotification(int userId, String message, String type) {
        createNotification(userId, message, type, null, null);
    }

    public void createNotification(int userId, String message, String type,
                                   String refType, Integer refId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            UserEntity user = em.find(UserEntity.class, userId);
            if (user == null) throw new IllegalArgumentException("User not found: " + userId);

            NotificationEntity n = new NotificationEntity();
            n.setUser(user);
            n.setMessage(message);
            n.setType(type);
            n.setRefType(refType);
            n.setRefId(refId);
            n.setIsRead(false);
            n.setCreatedAt(LocalDateTime.now());
            em.persist(n);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void markRead(int notificationId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            NotificationEntity n = em.find(NotificationEntity.class, notificationId);
            if (n != null) n.setIsRead(true);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }
}
