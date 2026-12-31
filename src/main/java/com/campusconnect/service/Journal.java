package com.campusconnect.service;

import com.campusconnect.dto.Views.*;
import com.campusconnect.entity.*;
import com.campusconnect.repository.*;
import static com.campusconnect.exception.CampusException.*;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Journal {
    private final AuditLogRepository audits;
    private final NotificationRepository notices;

    public Journal(AuditLogRepository audits, NotificationRepository notices) {
        this.audits = audits;
        this.notices = notices;
    }

    public void audit(Account actor, String action, String details) {
        AuditLog entry = new AuditLog();
        entry.actor = actor;
        entry.action = action;
        entry.details = details;
        audits.save(entry);
    }

    public void notify(Account recipient, String message, String link) { notifyOnce(recipient, message, link, null); }

    public void notifyOnce(Account recipient, String message, String link, String key) {
        if (key != null && notices.existsByDedupeKey(key)) return;
        Notification notice = new Notification();
        notice.recipient = recipient;
        notice.message = message;
        notice.link = link;
        notice.dedupeKey = key;
        notices.save(notice);
    }

    @Transactional(readOnly = true)
    public Slice<Notice> inbox(long recipient, int page) {
        return Slice.from(notices.findByRecipientIdOrderByCreatedAtDesc(recipient, ReadModels.page(page))
                .map(n -> new Notice(n.id, n.message, n.link, n.readFlag, n.createdAt)));
    }

    public long unread(long recipient) { return notices.countByRecipientIdAndReadFlagFalse(recipient); }

    @Transactional
    public void read(long recipient, long noticeId) {
        Notification notice = notices.findById(noticeId).orElseThrow(() -> missing("Notification"));
        if (notice.recipient.id != recipient) throw missing("Notification");
        notice.readFlag = true;
    }

    @Transactional
    public void readAll(long recipient) { notices.markAll(recipient, Instant.now()); }

    @Transactional(readOnly = true)
    public Slice<Audit> auditLog(int page) {
        return Slice.from(audits.findAllByOrderByCreatedAtDesc(ReadModels.page(page))
                .map(a -> new Audit(a.id, a.actor.name, a.action, a.details, a.createdAt)));
    }
}
