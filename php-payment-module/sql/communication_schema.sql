-- VistaMindora Education - Social Media & Communication MySQL Schema
-- Companion migration for PHP 8.2 + MySQL (Apache / XAMPP) deployments.
-- Note: For true real-time chat (typing indicators, instant push, presence),
-- connect to a WebSocket server (e.g., Ratchet / Swoole / Soketi) or Firebase Firestore
-- rather than HTTP polling against MySQL.

USE vistamindora_edu;

-- Extend users.role to support all 6 requested roles
ALTER TABLE users
  MODIFY COLUMN role ENUM(
    'super_admin',
    'administrator',
    'teacher',
    'student',
    'registrar',
    'finance_officer'
  ) NOT NULL DEFAULT 'student',
  ADD COLUMN IF NOT EXISTS blocked TINYINT(1) NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS last_seen_at DATETIME NULL;

CREATE TABLE IF NOT EXISTS conversations (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  topic VARCHAR(120) NOT NULL DEFAULT 'Direct Message',
  created_by BIGINT UNSIGNED NOT NULL,
  last_message_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_conv_creator FOREIGN KEY (created_by) REFERENCES users(id),
  INDEX idx_conv_last_msg (last_message_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS conversation_participants (
  conversation_id BIGINT UNSIGNED NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  unread_count INT UNSIGNED NOT NULL DEFAULT 0,
  last_read_at DATETIME NULL,
  PRIMARY KEY (conversation_id, user_id),
  CONSTRAINT fk_cp_conv FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE,
  CONSTRAINT fk_cp_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS messages (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  conversation_id BIGINT UNSIGNED NOT NULL,
  sender_id BIGINT UNSIGNED NOT NULL,
  body TEXT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_msg_conv FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE,
  CONSTRAINT fk_msg_sender FOREIGN KEY (sender_id) REFERENCES users(id),
  INDEX idx_msg_conv_created (conversation_id, created_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS message_attachments (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  message_id BIGINT UNSIGNED NOT NULL,
  file_name VARCHAR(160) NOT NULL,
  storage_path VARCHAR(255) NOT NULL,
  mime_type VARCHAR(120) NOT NULL,
  size_bytes INT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_att_msg FOREIGN KEY (message_id) REFERENCES messages(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS course_discussions (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  course_id BIGINT UNSIGNED NOT NULL,
  author_id BIGINT UNSIGNED NOT NULL,
  type ENUM('question', 'discussion', 'announcement') NOT NULL DEFAULT 'discussion',
  title VARCHAR(140) NOT NULL,
  body TEXT NOT NULL,
  pinned TINYINT(1) NOT NULL DEFAULT 0,
  locked TINYINT(1) NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_disc_course FOREIGN KEY (course_id) REFERENCES courses(id) ON DELETE CASCADE,
  CONSTRAINT fk_disc_author FOREIGN KEY (author_id) REFERENCES users(id),
  INDEX idx_disc_course_pinned (course_id, pinned, created_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS discussion_replies (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  discussion_id BIGINT UNSIGNED NOT NULL,
  author_id BIGINT UNSIGNED NOT NULL,
  body TEXT NOT NULL,
  is_official_answer TINYINT(1) NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_reply_disc FOREIGN KEY (discussion_id) REFERENCES course_discussions(id) ON DELETE CASCADE,
  CONSTRAINT fk_reply_author FOREIGN KEY (author_id) REFERENCES users(id),
  INDEX idx_reply_disc (discussion_id, created_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS notifications (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  category ENUM('payment', 'message', 'announcement', 'discussion', 'support', 'system') NOT NULL DEFAULT 'system',
  title VARCHAR(120) NOT NULL,
  message VARCHAR(400) NOT NULL,
  target_id VARCHAR(128) NULL,
  is_read TINYINT(1) NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_notif_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_notif_user_read (user_id, is_read, created_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS social_media_links (
  platform_code VARCHAR(40) PRIMARY KEY,
  label VARCHAR(80) NOT NULL,
  url VARCHAR(500) NOT NULL DEFAULT '',
  enabled TINYINT(1) NOT NULL DEFAULT 1,
  sort_order INT NOT NULL DEFAULT 0,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS message_reports (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  reporter_id BIGINT UNSIGNED NOT NULL,
  target_type ENUM('message', 'discussion', 'reply', 'user') NOT NULL,
  target_id BIGINT UNSIGNED NOT NULL,
  reason VARCHAR(300) NOT NULL,
  status ENUM('open', 'resolved', 'dismissed') NOT NULL DEFAULT 'open',
  admin_note VARCHAR(400) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_rep_user FOREIGN KEY (reporter_id) REFERENCES users(id),
  INDEX idx_rep_status (status, created_at)
) ENGINE=InnoDB;

INSERT INTO social_media_links (platform_code, label, url, enabled, sort_order)
VALUES
  ('TELEGRAM_COMMUNITY', 'Education Community', 'https://t.me/VistaMindoraEducation', 1, 1),
  ('TELEGRAM_DIRECT', 'Chat with VistaMindora', 'https://t.me/VistaMindora', 1, 2),
  ('YOUTUBE', 'YouTube Channel', 'https://www.youtube.com/@schools-of-Tech-Business_Group', 1, 3),
  ('FACEBOOK', 'Facebook', '', 0, 4),
  ('INSTAGRAM', 'Instagram', '', 0, 5),
  ('TIKTOK', 'TikTok', '', 0, 6),
  ('WHATSAPP', 'WhatsApp', '', 0, 7)
ON DUPLICATE KEY UPDATE label = VALUES(label);
