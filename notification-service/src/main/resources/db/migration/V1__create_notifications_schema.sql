CREATE TABLE notifications (
    id                BIGSERIAL PRIMARY KEY,
    recipient_user_id BIGINT       NOT NULL,
    recipient_name    VARCHAR(50),
    title             VARCHAR(200) NOT NULL,
    message           VARCHAR(1000) NOT NULL,
    type              VARCHAR(30)  NOT NULL,
    channel           VARCHAR(20)  NOT NULL,
    status            VARCHAR(20)  NOT NULL,
    link              VARCHAR(300),
    attempts          INT          NOT NULL DEFAULT 0,
    next_attempt_at   TIMESTAMPTZ,
    last_error        VARCHAR(300),
    sent_at           TIMESTAMPTZ,
    read_at           TIMESTAMPTZ,
    created_at        TIMESTAMPTZ  NOT NULL,
    updated_at        TIMESTAMPTZ  NOT NULL,
    version           BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT ck_notification_channel CHECK (channel IN ('IN_APP', 'WEBHOOK')),
    CONSTRAINT ck_notification_status CHECK (status IN ('QUEUED', 'SENT', 'FAILED'))
);
CREATE INDEX idx_notifications_inbox ON notifications (recipient_user_id, channel, created_at DESC);
CREATE INDEX idx_notifications_unread ON notifications (recipient_user_id) WHERE read_at IS NULL AND channel = 'IN_APP';
CREATE INDEX idx_notifications_due ON notifications (next_attempt_at) WHERE status = 'QUEUED';
