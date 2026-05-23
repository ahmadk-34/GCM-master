package server;

import common.Notification;
import jakarta.persistence.EntityManager;
import server.entity.CityVersionEntity;
import server.entity.NotificationEntity;
import server.entity.UserEntity;

import java.time.LocalDateTime;
import java.util.List;

public class NotificationRepository {

    public List<Notification> getByUser(int userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            dismissStalePendingVersionAlerts(em, userId);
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

    /**
     * Marks unread {@code PENDING_VERSION_APPROVAL} alerts read when the version row is missing or no longer {@code PENDING}.
     * Prevents the banner from linking to "Version is not pending approval" on review.
     */
    private void dismissStalePendingVersionAlerts(EntityManager em, int userId) {
        EntityManager txEm = em;
        boolean began = false;
        try {
            if (!txEm.getTransaction().isActive()) {
                txEm.getTransaction().begin();
                began = true;
            }
            List<NotificationEntity> alerts = txEm.createQuery(
                    "SELECT n FROM NotificationEntity n WHERE n.user.id = :userId AND n.isRead = false "
                            + "AND n.type = 'PENDING_VERSION_APPROVAL' AND n.refType = 'VERSION' AND n.refId IS NOT NULL",
                    NotificationEntity.class
            ).setParameter("userId", userId).getResultList();

            for (NotificationEntity n : alerts) {
                Integer versionId = n.getRefId();
                if (versionId == null) continue;
                CityVersionEntity version = txEm.find(CityVersionEntity.class, versionId);
                if (version == null || !"PENDING".equals(version.getStatus())) {
                    n.setIsRead(true);
                }
            }
            if (began) {
                txEm.getTransaction().commit();
            }
        } catch (RuntimeException e) {
            if (began && txEm.getTransaction().isActive()) {
                txEm.getTransaction().rollback();
            }
            throw e;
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

    /** Marks matching unread notifications (e.g. after version/price approval). */
    public int markReadByTypeAndRef(String type, String refType, int refId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            int n = em.createQuery(
                    "UPDATE NotificationEntity n SET n.isRead = true "
                            + "WHERE n.type = :type AND n.refType = :refType AND n.refId = :refId AND n.isRead = false"
            ).setParameter("type", type)
                    .setParameter("refType", refType)
                    .setParameter("refId", refId)
                    .executeUpdate();
            em.getTransaction().commit();
            return n;
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Batch dismiss for grouped banner “Dismiss all”. */
    public int markAllRead(int userId, List<Integer> notificationIds) {
        if (notificationIds == null || notificationIds.isEmpty()) return 0;
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            int n = em.createQuery(
                    "UPDATE NotificationEntity n SET n.isRead = true "
                            + "WHERE n.user.id = :userId AND n.id IN :ids AND n.isRead = false"
            ).setParameter("userId", userId).setParameter("ids", notificationIds).executeUpdate();
            em.getTransaction().commit();
            return n;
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
