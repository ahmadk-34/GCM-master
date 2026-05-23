package server;

import common.CityVersion;
import common.VersionDetailDTO;
import jakarta.persistence.EntityManager;
import server.entity.CityEntity;
import server.entity.CityVersionEntity;
import server.entity.UserEntity;

import java.time.LocalDateTime;
import java.util.List;

public class CityVersionRepository {

    public List<CityVersion> getPendingVersions() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<CityVersionEntity> list = em.createQuery(
                    "SELECT v FROM CityVersionEntity v JOIN FETCH v.city " +
                            "WHERE v.status = 'PENDING' ORDER BY v.submittedDate",
                    CityVersionEntity.class
            ).getResultList();
            return list.stream().map(this::toDTO).toList();
        }
    }

    public int submitVersion(int cityId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityEntity city = em.find(CityEntity.class, cityId);
            if (city == null) throw new IllegalArgumentException("City not found: " + cityId);

            Long pending = em.createQuery(
                    "SELECT COUNT(v) FROM CityVersionEntity v WHERE v.city.id = :cid AND v.status = 'PENDING'",
                    Long.class
            ).setParameter("cid", cityId).getSingleResult();
            if (pending != null && pending > 0) {
                throw new IllegalStateException("A version is already pending approval for this city.");
            }

            int nextVersion = city.getVersion() + 1;

            CityVersionEntity v = new CityVersionEntity();
            v.setCity(city);
            v.setVersionNumber(nextVersion);
            v.setStatus("PENDING");
            v.setSubmittedDate(LocalDateTime.now());
            em.persist(v);
            em.getTransaction().commit();
            return v.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void approveVersion(int versionId, int approvedByUserId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityVersionEntity v = em.find(CityVersionEntity.class, versionId);
            if (v == null) throw new IllegalArgumentException("Version not found: " + versionId);
            if (!"PENDING".equals(v.getStatus())) {
                throw new IllegalStateException("Version is not pending approval.");
            }
            UserEntity approver = em.find(UserEntity.class, approvedByUserId);

            v.setStatus("APPROVED");
            v.setApprovedBy(approver);
            v.setApprovedDate(LocalDateTime.now());

            // Update city version and approval status
            CityEntity city = v.getCity();
            city.setVersion(v.getVersionNumber());
            city.setIsApproved(true);
            refreshPublishedSnapshot(em, city);

            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Stores counts and description length so the next pending review can diff against this publish. */
    private void refreshPublishedSnapshot(EntityManager em, CityEntity city) {
        int cid = city.getId();
        long maps = countMaps(em, cid);
        long pois = countPois(em, cid);
        long tours = countTours(em, cid);
        city.setPublishedMapCount((int) maps);
        city.setPublishedPoiCount((int) pois);
        city.setPublishedTourCount((int) tours);
        String d = city.getDescription();
        city.setPublishedDescriptionLength(d != null ? d.length() : 0);
    }

    private long countMaps(EntityManager em, int cityId) {
        return em.createQuery(
                        "SELECT COUNT(m) FROM MapEntity m WHERE m.city.id = :cid", Long.class)
                .setParameter("cid", cityId)
                .getSingleResult();
    }

    private long countPois(EntityManager em, int cityId) {
        return em.createQuery(
                        "SELECT COUNT(p) FROM PointOfInterestEntity p WHERE p.map.city.id = :cid", Long.class)
                .setParameter("cid", cityId)
                .getSingleResult();
    }

    private long countTours(EntityManager em, int cityId) {
        return em.createQuery(
                        "SELECT COUNT(t) FROM TourEntity t WHERE t.city.id = :cid", Long.class)
                .setParameter("cid", cityId)
                .getSingleResult();
    }

    public VersionDetailDTO getVersionDetail(int versionId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            CityVersionEntity v = em.find(CityVersionEntity.class, versionId);
            if (v == null) throw new IllegalArgumentException("Version not found: " + versionId);
            if (!"PENDING".equals(v.getStatus())) {
                throw new IllegalStateException("Version is not pending approval.");
            }
            CityEntity city = v.getCity();
            CityVersion dto = toDTO(v);
            String diff = buildDiffText(em, city, v);
            return new VersionDetailDTO(dto, diff);
        }
    }

    private String buildDiffText(EntityManager em, CityEntity city, CityVersionEntity pending) {
        int cid = city.getId();
        long curMaps = countMaps(em, cid);
        long curPois = countPois(em, cid);
        long curTours = countTours(em, cid);
        String desc = city.getDescription();
        int curDescLen = desc != null ? desc.length() : 0;

        int pubM = city.getPublishedMapCount() != null ? city.getPublishedMapCount() : 0;
        int pubP = city.getPublishedPoiCount() != null ? city.getPublishedPoiCount() : 0;
        int pubT = city.getPublishedTourCount() != null ? city.getPublishedTourCount() : 0;
        int pubD = city.getPublishedDescriptionLength() != null ? city.getPublishedDescriptionLength() : 0;

        long dM = curMaps - pubM;
        long dP = curPois - pubP;
        long dT = curTours - pubT;
        long dD = curDescLen - pubD;

        StringBuilder sb = new StringBuilder(512);
        sb.append("This submission proposes publishing version ").append(pending.getVersionNumber())
                .append(" for \"").append(city.getName()).append("\".\n\n");
        sb.append("Currently published catalog baseline (after the last approval) was:\n");
        sb.append("  • Maps: ").append(pubM).append("\n");
        sb.append("  • POIs: ").append(pubP).append("\n");
        sb.append("  • Tours: ").append(pubT).append("\n");
        sb.append("  • Description length: ").append(pubD).append(" characters\n\n");
        sb.append("Draft content now (what you are about to approve) is:\n");
        sb.append("  • Maps: ").append(curMaps).append(" (").append(formatDelta(dM)).append(")\n");
        sb.append("  • POIs: ").append(curPois).append(" (").append(formatDelta(dP)).append(")\n");
        sb.append("  • Tours: ").append(curTours).append(" (").append(formatDelta(dT)).append(")\n");
        sb.append("  • Description length: ").append(curDescLen).append(" chars (").append(formatDelta(dD)).append(")\n\n");
        if (desc != null && !desc.isBlank()) {
            String preview = desc.length() > 800 ? desc.substring(0, 800) + "…" : desc;
            sb.append("Description preview:\n").append(preview).append("\n\n");
        }
        sb.append("City version number on record before this approval: v").append(city.getVersion())
                .append(". Approving will publish v").append(pending.getVersionNumber())
                .append(" and update the customer-visible baseline.");
        return sb.toString();
    }

    private static String formatDelta(long d) {
        if (d == 0) return "no change";
        if (d > 0) return "+" + d + " vs baseline";
        return d + " vs baseline";
    }

    public void rejectVersion(int versionId, String reason) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityVersionEntity v = em.find(CityVersionEntity.class, versionId);
            if (v == null) throw new IllegalArgumentException("Version not found: " + versionId);
            if (!"PENDING".equals(v.getStatus())) {
                throw new IllegalStateException("Version is not pending approval.");
            }
            v.setStatus("REJECTED");
            v.setRejectionReason(reason);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    private CityVersion toDTO(CityVersionEntity v) {
        return new CityVersion(
                v.getId(), v.getCity().getId(), v.getCity().getName(),
                v.getVersionNumber(), v.getStatus(),
                v.getApprovedBy() != null ? v.getApprovedBy().getId() : null,
                v.getApprovedDate() != null ? v.getApprovedDate().toString() : null,
                v.getSubmittedDate() != null ? v.getSubmittedDate().toString() : null,
                v.getRejectionReason()
        );
    }
}
