package com.devopshub.notification.repository;

import com.devopshub.notification.entity.Notification;
import com.devopshub.notification.entity.NotificationChannel;
import com.devopshub.notification.entity.NotificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query("""
            select n from Notification n
            where n.recipientUserId = :userId and n.channel = com.devopshub.notification.entity.NotificationChannel.IN_APP
              and (:unreadOnly = false or n.readAt is null)
            """)
    Page<Notification> inbox(Long userId, boolean unreadOnly, Pageable pageable);

    @Query("""
            select count(n) from Notification n
            where n.recipientUserId = :userId and n.channel = com.devopshub.notification.entity.NotificationChannel.IN_APP
              and n.readAt is null
            """)
    long unreadCount(Long userId);

    Optional<Notification> findByIdAndRecipientUserId(Long id, Long recipientUserId);

    @Modifying
    @Query("""
            update Notification n set n.readAt = :now
            where n.recipientUserId = :userId and n.channel = com.devopshub.notification.entity.NotificationChannel.IN_APP
              and n.readAt is null
            """)
    int markAllRead(Long userId, Instant now);

    @Query("""
            select n from Notification n
            where n.status = :status and n.nextAttemptAt <= :now
            order by n.nextAttemptAt
            """)
    List<Notification> findDue(NotificationStatus status, Instant now, Pageable pageable);

    @Modifying
    @Query("delete from Notification n where n.createdAt < :cutoff and (n.readAt is not null or n.channel <> com.devopshub.notification.entity.NotificationChannel.IN_APP)")
    int deleteOld(Instant cutoff);
}
