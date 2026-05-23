package server.control;

import common.Notification;
import server.NotificationRepository;

import java.util.List;

/**
 * In-app notifications for a user (reminders, version updates, etc.): list, create, mark read.
 */
public class NotificationController {

    private final NotificationRepository repo = new NotificationRepository();

    public List<Notification> getNotifications(int userId) {
        return repo.getByUser(userId);
    }

    public void createNotification(int userId, String message, String type) {
        repo.createNotification(userId, message, type);
    }

    public void markRead(int notificationId) {
        repo.markRead(notificationId);
    }

    public int markAllRead(int userId, java.util.List<Integer> notificationIds) {
        return repo.markAllRead(userId, notificationIds);
    }
}
