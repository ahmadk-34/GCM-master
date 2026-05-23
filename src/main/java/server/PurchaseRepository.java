package server;

import common.Purchase;
import jakarta.persistence.EntityManager;
import server.entity.CityEntity;
import server.entity.CustomerEntity;
import server.entity.OneTimeMapDownloadEntity;
import server.entity.PurchaseEntity;

import java.time.LocalDate;
import java.util.List;

public class PurchaseRepository {

    public record OneTimePurchaseResult(int purchaseId, String message) {}

    /**
     * Result of authorizing a map archive / visit-list download.
     * §8 statistics count only {@link #viaActiveSubscription} downloads toward subscriber metrics.
     */
    public record DownloadSlotResult(boolean allowed, boolean viaActiveSubscription) {
        public static DownloadSlotResult denied() {
            return new DownloadSlotResult(false, false);
        }
    }

    /** All purchases for a customer (by userId) */
    public List<Purchase> getPurchasesByUser(int userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<PurchaseEntity> list = em.createQuery(
                    "SELECT p FROM PurchaseEntity p JOIN FETCH p.city " +
                            "WHERE p.customer.user.id = :userId ORDER BY p.purchaseDate DESC",
                    PurchaseEntity.class
            ).setParameter("userId", userId).getResultList();

            return list.stream().map(this::toDTO).toList();
        }
    }

    /** Active purchases only (for viewing/downloading) */
    public List<Purchase> getActivePurchases(int userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<PurchaseEntity> list = em.createQuery(
                    "SELECT p FROM PurchaseEntity p JOIN FETCH p.city " +
                            "WHERE p.customer.user.id = :userId AND p.active = true " +
                            "ORDER BY p.purchaseDate DESC",
                    PurchaseEntity.class
            ).setParameter("userId", userId).getResultList();

            return list.stream().map(this::toDTO).toList();
        }
    }

    /**
     * One-time purchase; 10% discount if the customer had a subscription for this city that has expired
     * (maps requirement: discount for former subscribers buying after expiry).
     */
    public OneTimePurchaseResult purchaseOneTimeResult(int userId, int cityId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CustomerEntity customer = findCustomer(em, userId);
            CityEntity city = em.find(CityEntity.class, cityId);
            if (city == null) throw new IllegalArgumentException("City not found: " + cityId);
            if (!Boolean.TRUE.equals(city.getIsApproved())) {
                throw new IllegalArgumentException(
                        "This city is not yet approved for release — purchases open after the content manager publishes a version");
            }

            Long existingOt = em.createQuery(
                    "SELECT COUNT(p) FROM PurchaseEntity p WHERE p.customer.id = :cid AND p.city.id = :cityId "
                            + "AND p.purchaseType = 'ONE_TIME' AND p.active = true",
                    Long.class
            ).setParameter("cid", customer.getId()).setParameter("cityId", cityId).getSingleResult();
            if (existingOt != null && existingOt > 0) {
                throw new IllegalArgumentException("You already have an active one-time purchase for this city");
            }

            boolean discount = hadExpiredSubscription(em, customer.getId(), cityId);
            double list = city.getOneTimePrice() != null ? city.getOneTimePrice() : 0.0;
            double price = discount ? list * 0.9 : list;

            PurchaseEntity p = new PurchaseEntity();
            p.setCustomer(customer);
            p.setCity(city);
            p.setPurchaseType("ONE_TIME");
            p.setPurchaseDate(LocalDate.now());
            p.setVersionAtPurchase(city.getVersion());
            p.setPricePaid(price);
            p.setActive(true);
            em.persist(p);
            em.getTransaction().commit();
            String msg = discount
                    ? "Purchase complete (10% discount applied — former subscriber for this city)"
                    : "Purchase complete";
            return new OneTimePurchaseResult(p.getId(), msg);
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    private boolean hadExpiredSubscription(EntityManager em, int customerEntityId, int cityId) {
        Long n = em.createQuery(
                "SELECT COUNT(p) FROM PurchaseEntity p WHERE p.customer.id = :cid AND p.city.id = :cityId "
                        + "AND p.purchaseType = 'SUBSCRIPTION' AND p.active = false "
                        + "AND p.expiryDate IS NOT NULL AND p.expiryDate < :today",
                Long.class
        ).setParameter("cid", customerEntityId).setParameter("cityId", cityId)
                .setParameter("today", LocalDate.now()).getSingleResult();
        return n != null && n > 0;
    }

    /** @deprecated use {@link #purchaseOneTimeResult(int, int)} */
    public int purchaseOneTime(int userId, int cityId) {
        return purchaseOneTimeResult(userId, cityId).purchaseId();
    }

    public int purchaseSubscription(int userId, int cityId, int months) {
        if (months < 1 || months > 6) throw new IllegalArgumentException("Subscription 1-6 months only");
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CustomerEntity customer = findCustomer(em, userId);
            CityEntity city = em.find(CityEntity.class, cityId);
            if (city == null) throw new IllegalArgumentException("City not found: " + cityId);
            if (!Boolean.TRUE.equals(city.getIsApproved())) {
                throw new IllegalArgumentException(
                        "This city is not yet approved for release — purchases open after the content manager publishes a version");
            }

            PurchaseEntity p = new PurchaseEntity();
            p.setCustomer(customer);
            p.setCity(city);
            p.setPurchaseType("SUBSCRIPTION");
            p.setPurchaseDate(LocalDate.now());
            p.setExpiryDate(LocalDate.now().plusMonths(months));
            p.setVersionAtPurchase(city.getVersion());
            p.setPricePaid(city.getSubscriptionPrice() * months);
            p.setActive(true);
            em.persist(p);
            em.getTransaction().commit();
            return p.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Renew subscription with 10% discount. Returns [newPurchaseId, cityId]. */
    public int[] renewSubscription(int purchaseId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            PurchaseEntity old = em.find(PurchaseEntity.class, purchaseId);
            if (old == null) throw new IllegalArgumentException("Purchase not found: " + purchaseId);
            if (!"SUBSCRIPTION".equals(old.getPurchaseType()))
                throw new IllegalArgumentException("Not a subscription");
            if (Boolean.TRUE.equals(old.getCancelled())) {
                throw new IllegalArgumentException(
                        "This subscription was cancelled. You can buy a new subscription after it expires.");
            }

            long originalMonths = java.time.temporal.ChronoUnit.MONTHS.between(
                    old.getPurchaseDate(), old.getExpiryDate());
            if (originalMonths < 1) originalMonths = 1;

            CityEntity city = old.getCity();
            if (!Boolean.TRUE.equals(city.getIsApproved())) {
                throw new IllegalArgumentException(
                        "This city is no longer approved for public subscription — contact support");
            }
            double discount = 0.10;
            double price = city.getSubscriptionPrice() * originalMonths * (1 - discount);

            old.setActive(false);

            PurchaseEntity renew = new PurchaseEntity();
            renew.setCustomer(old.getCustomer());
            renew.setCity(city);
            renew.setPurchaseType("SUBSCRIPTION");
            renew.setPurchaseDate(LocalDate.now());
            renew.setExpiryDate(LocalDate.now().plusMonths(originalMonths));
            renew.setVersionAtPurchase(city.getVersion());
            renew.setPricePaid(price);
            renew.setActive(true);
            renew.setExpiryReminderSent(false);
            em.persist(renew);

            em.getTransaction().commit();
            return new int[]{renew.getId(), city.getId()};
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Cancel subscription auto-renewal; access remains until expiry. */
    public void cancelSubscription(int userId, int purchaseId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            PurchaseEntity p = em.find(PurchaseEntity.class, purchaseId);
            if (p == null) throw new IllegalArgumentException("Purchase not found: " + purchaseId);
            if (p.getCustomer().getUser().getId() != userId) {
                throw new IllegalArgumentException("You can only cancel your own purchases");
            }
            if (!"SUBSCRIPTION".equals(p.getPurchaseType())) {
                throw new IllegalArgumentException("Only subscriptions can be cancelled");
            }
            if (!Boolean.TRUE.equals(p.getActive())) {
                throw new IllegalArgumentException("This subscription is not active");
            }
            if (Boolean.TRUE.equals(p.getCancelled())) {
                throw new IllegalArgumentException("This subscription is already cancelled");
            }
            p.setCancelled(true);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Check if user has active purchase for a city */
    public boolean hasAccess(int userId, int cityId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            Long count = em.createQuery(
                    "SELECT COUNT(p) FROM PurchaseEntity p " +
                            "WHERE p.customer.user.id = :userId AND p.city.id = :cityId AND p.active = true",
                    Long.class
            ).setParameter("userId", userId).setParameter("cityId", cityId).getSingleResult();
            return count > 0;
        }
    }

    /** Active one-time purchase for this city (per-map download slot limits; see {@link #tryConsumeDownloadSlot}). */
    public boolean hasActiveOneTimePurchase(int userId, int cityId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            Long count = em.createQuery(
                    "SELECT COUNT(p) FROM PurchaseEntity p " +
                            "WHERE p.customer.user.id = :userId AND p.city.id = :cityId AND p.active = true " +
                            "AND p.purchaseType = 'ONE_TIME'",
                    Long.class
            ).setParameter("userId", userId).setParameter("cityId", cityId).getSingleResult();
            return count != null && count > 0;
        }
    }

    /** Find subscriptions expiring in N days (for notifications) */
    public List<PurchaseEntity> findExpiringSubscriptions(int daysFromNow) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            LocalDate targetDate = LocalDate.now().plusDays(daysFromNow);
            return em.createQuery(
                    "SELECT p FROM PurchaseEntity p JOIN FETCH p.customer JOIN FETCH p.city " +
                            "WHERE p.purchaseType = 'SUBSCRIPTION' AND p.active = true " +
                            "AND p.expiryDate = :target AND p.expiryReminderSent = false",
                    PurchaseEntity.class
            ).setParameter("target", targetDate).getResultList();
        }
    }

    /** Deactivate expired subscriptions */
    public int deactivateExpired() {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            int count = em.createQuery(
                    "UPDATE PurchaseEntity p SET p.active = false " +
                            "WHERE p.purchaseType = 'SUBSCRIPTION' AND p.active = true " +
                            "AND p.expiryDate < :today"
            ).setParameter("today", LocalDate.now()).executeUpdate();
            em.getTransaction().commit();
            return count;
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Get user IDs of all customers with active purchases for a given city */
    public List<Integer> findActivePurchaserUserIds(int cityId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery(
                    "SELECT DISTINCT p.customer.user.id FROM PurchaseEntity p " +
                            "WHERE p.city.id = :cityId AND p.active = true",
                    Integer.class
            ).setParameter("cityId", cityId).getResultList();
        }
    }

    private CustomerEntity findCustomer(EntityManager em, int userId) {
        CustomerEntity c = em.createQuery(
                "SELECT c FROM CustomerEntity c WHERE c.user.id = :userId",
                CustomerEntity.class
        ).setParameter("userId", userId).getResultStream().findFirst().orElse(null);
        if (c == null) throw new IllegalArgumentException("Customer not found for userId: " + userId);
        return c;
    }

    public void markExpiryReminderSent(int purchaseId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            PurchaseEntity p = em.find(PurchaseEntity.class, purchaseId);
            if (p != null) {
                p.setExpiryReminderSent(true);
            }
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    private Purchase toDTO(PurchaseEntity p) {
        boolean consumed = Boolean.TRUE.equals(p.getOneTimeDownloadUsed());
        boolean cityOk = Boolean.TRUE.equals(p.getCity().getIsApproved());
        return new Purchase(
                p.getId(), p.getCustomer().getId(), p.getCity().getId(),
                p.getCity().getName(), p.getPurchaseType(),
                p.getPurchaseDate().toString(),
                p.getExpiryDate() != null ? p.getExpiryDate().toString() : null,
                p.getVersionAtPurchase(), p.getPricePaid(), p.getActive(),
                consumed,
                cityOk,
                Boolean.TRUE.equals(p.getCancelled())
        );
    }

    /**
     * Subscription: unlimited downloads during the term. One-time: one per map per kind via {@link OneTimeMapDownloadEntity}.
     */
    public boolean tryConsumeArchiveDownloadSlot(int userId, int cityId) {
        return tryConsumeDownloadSlotResult(userId, cityId, null, "ARCHIVE").allowed();
    }

    /**
     * Consumes one download slot: one-time = first free slot per map/kind; else active subscription = allowed (no cap).
     */
    public boolean tryConsumeDownloadSlot(int userId, int cityId, Integer mapId, String kind) {
        return tryConsumeDownloadSlotResult(userId, cityId, mapId, kind).allowed();
    }

    /**
     * Same as {@link #tryConsumeDownloadSlot} but exposes whether the allowance used an active subscription.
     */
    public DownloadSlotResult tryConsumeDownloadSlotResult(int userId, int cityId, Integer mapId, String kind) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            if (mapId == null || kind == null || kind.isBlank()) {
                em.getTransaction().rollback();
                return DownloadSlotResult.denied();
            }
            PurchaseEntity ot = em.createQuery(
                    "SELECT p FROM PurchaseEntity p WHERE p.customer.user.id = :uid "
                            + "AND p.city.id = :cid AND p.active = true AND p.purchaseType = 'ONE_TIME'",
                    PurchaseEntity.class
            ).setParameter("uid", userId).setParameter("cid", cityId)
                    .setMaxResults(1).getResultStream().findFirst().orElse(null);
            if (ot != null) {
                Long oneTimeUses = em.createQuery(
                        "SELECT COUNT(d) FROM OneTimeMapDownloadEntity d "
                                + "WHERE d.purchase.id = :pid AND d.mapId = :mid AND d.downloadKind = :kind",
                        Long.class
                ).setParameter("pid", ot.getId())
                        .setParameter("mid", mapId)
                        .setParameter("kind", kind)
                        .getSingleResult();
                if (oneTimeUses == null || oneTimeUses == 0) {
                    OneTimeMapDownloadEntity rec = new OneTimeMapDownloadEntity();
                    rec.setPurchase(ot);
                    rec.setMapId(mapId);
                    rec.setDownloadKind(kind);
                    em.persist(rec);
                    em.getTransaction().commit();
                    return new DownloadSlotResult(true, false);
                }
            }
            PurchaseEntity sub = em.createQuery(
                    "SELECT p FROM PurchaseEntity p WHERE p.customer.user.id = :uid "
                            + "AND p.city.id = :cid AND p.active = true AND p.purchaseType = 'SUBSCRIPTION'",
                    PurchaseEntity.class
            ).setParameter("uid", userId).setParameter("cid", cityId)
                    .setMaxResults(1).getResultStream().findFirst().orElse(null);
            if (sub == null) {
                em.getTransaction().rollback();
                return DownloadSlotResult.denied();
            }
            em.getTransaction().commit();
            return new DownloadSlotResult(true, true);
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }
}
