package com.recipehub.notification;

import com.recipehub.common.ApiException;
import com.recipehub.common.PageResponse;
import com.recipehub.common.Text;
import com.recipehub.user.User;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class NotificationService {
    private final NotificationRepository repo;

    public NotificationService(NotificationRepository repo) {
        this.repo = repo;
    }

    public record NotificationView(Long id, NotificationType type, String message, String link, boolean read,
                                   Instant createdAt) {
        static NotificationView from(Notification n) {
            return new NotificationView(n.getId(), n.getType(), n.getMessage(), n.getLink(), n.getReadAt() != null,
                    n.getCreatedAt());
        }
    }

    /** Creates a notification unless the actor is the recipient (no self-notifications). */
    @Transactional
    public void notify(User recipient, Long actorId, NotificationType type, String message, String link) {
        if (recipient == null || recipient.getId().equals(actorId)) return;
        Notification n = new Notification();
        n.setUser(recipient);
        n.setType(type);
        n.setMessage(Text.truncate(message, 300));
        n.setLink(link);
        repo.save(n);
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationView> list(Long userId, int page, int size) {
        return PageResponse.of(repo.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(page, size)),
                NotificationView::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return repo.countByUserIdAndReadAtIsNull(userId);
    }

    @Transactional
    public void markRead(Long userId, Long id) {
        Notification n = repo.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Notification"));
        if (n.getReadAt() == null) n.setReadAt(Instant.now());
    }

    @Transactional
    public void markAllRead(Long userId) {
        repo.markAllRead(userId, Instant.now());
    }
}
