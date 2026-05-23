package server.control;

import common.CityVersion;
import common.VersionDetailDTO;
import jakarta.persistence.EntityManager;
import server.CityVersionRepository;
import server.JPAUtil;
import server.NotificationRepository;
import server.PurchaseRepository;
import server.UserRepository;
import server.entity.CityVersionEntity;

import java.util.List;

/**
 * Publish workflow: submit city for approval, list pending versions, load detail for review, approve/reject,
 * and broadcast notifications / purchase invalidation when a version goes live.
 */
public class VersionController {

    private final CityVersionRepository versionRepo = new CityVersionRepository();
    private final NotificationRepository notifRepo = new NotificationRepository();
    private final PurchaseRepository purchaseRepo = new PurchaseRepository();
    private final UserRepository userRepo = new UserRepository();

    public List<CityVersion> getPendingVersions() {
        return versionRepo.getPendingVersions();
    }

    public int submitVersion(int cityId) {
        int versionId = versionRepo.submitVersion(cityId);
        notifyApproversOfPendingVersion(versionId);
        return versionId;
    }

    private void notifyApproversOfPendingVersion(int versionId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            CityVersionEntity v = em.find(CityVersionEntity.class, versionId);
            if (v == null) return;
            String cityName = v.getCity().getName();
            int vn = v.getVersionNumber();
            String msg = "Version " + vn + " of \"" + cityName + "\" is waiting for approval.";
            for (int uid : userRepo.findUserIdsByRoles("COMPANY_MANAGER", "CONTENT_MANAGER")) {
                notifRepo.createNotification(uid, msg, "PENDING_VERSION_APPROVAL", "VERSION", versionId);
            }
        } catch (Exception e) {
            System.err.println("[VERSION] Failed to notify approvers: " + e.getMessage());
        }
    }

    public void approveVersion(int versionId, int approvedBy) {
        versionRepo.approveVersion(versionId, approvedBy);
        notifRepo.markReadByTypeAndRef("PENDING_VERSION_APPROVAL", "VERSION", versionId);

        // In-app notification for active purchasers of this city
        try (EntityManager em = JPAUtil.createEntityManager()) {
            CityVersionEntity ve = em.find(CityVersionEntity.class, versionId);
            if (ve != null) {
                int cityId = ve.getCity().getId();
                String cityName = ve.getCity().getName();
                List<Integer> userIds = purchaseRepo.findActivePurchaserUserIds(cityId);
                for (int uid : userIds) {
                    String body = "A new version of maps for '" + cityName + "' (v" + ve.getVersionNumber()
                            + ") has been published.";
                    notifRepo.createNotification(uid, body, "NEW_VERSION", "CITY", cityId);
                }
            }
        } catch (Exception e) {
            System.err.println("[VERSION] Failed to create new-version notifications: " + e.getMessage());
        }
    }

    public void rejectVersion(int versionId, String reason) {
        versionRepo.rejectVersion(versionId, reason);
        notifRepo.markReadByTypeAndRef("PENDING_VERSION_APPROVAL", "VERSION", versionId);
    }

    public VersionDetailDTO getVersionDetail(int versionId) {
        return versionRepo.getVersionDetail(versionId);
    }
}
