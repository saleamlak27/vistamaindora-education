-- VistaMindora Education — Online Examination System, Chat Read Receipts & Telegram Integration
-- Additive MySQL 8+ / MariaDB 10.6+ migration script.
-- Safe to run on top of existing sql/schema.sql and sql/communication_schema.sql without dropping records.

USE vistamindora_edu;

-- 1. Safely extend existing core tables (preserves all existing users & courses)
ALTER TABLE users
  ADD COLUMN IF NOT EXISTS avatar_url VARCHAR(500) NULL,
  ADD COLUMN IF NOT EXISTS google_sub VARCHAR(128) NULL UNIQUE,
  ADD COLUMN IF NOT EXISTS bio VARCHAR(300) NULL,
  ADD COLUMN IF NOT EXISTS online_at DATETIME NULL,
  ADD COLUMN IF NOT EXISTS email_notifications TINYINT(1) NOT NULL DEFAULT 1;

ALTER TABLE courses
  ADD COLUMN IF NOT EXISTS instructor_id BIGINT UNSIGNED NULL,
  ADD COLUMN IF NOT EXISTS category VARCHAR(80) NOT NULL DEFAULT 'General',
  ADD COLUMN IF NOT EXISTS level ENUM('Beginner', 'Intermediate', 'Advanced') NOT NULL DEFAULT 'Beginner',
  ADD COLUMN IF NOT EXISTS thumbnail_url VARCHAR(500) NULL,
  ADD COLUMN IF NOT EXISTS duration_label VARCHAR(60) NOT NULL DEFAULT 'Self-paced';

-- 2. Examination System Tables
CREATE TABLE IF NOT EXISTS question_categories (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL UNIQUE,
  description VARCHAR(300) NULL,
  created_by BIGINT UNSIGNED NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_qcat_user FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS exams (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  course_id BIGINT UNSIGNED NOT NULL,
  instructor_id BIGINT UNSIGNED NOT NULL,
  title VARCHAR(180) NOT NULL,
  subject VARCHAR(120) NULL,
  description TEXT NULL,
  instructions TEXT NULL,
  exam_date DATE NULL,
  start_time DATETIME NULL,
  end_time DATETIME NULL,
  duration_minutes INT UNSIGNED NOT NULL DEFAULT 30,
  total_marks DECIMAL(8,2) NOT NULL DEFAULT 0.00,
  pass_mark DECIMAL(8,2) NOT NULL DEFAULT 50.00,
  max_attempts INT UNSIGNED NOT NULL DEFAULT 1,
  status ENUM('draft', 'scheduled', 'published', 'closed') NOT NULL DEFAULT 'draft',
  result_publish_mode ENUM('immediate', 'manual') NOT NULL DEFAULT 'manual',
  show_answers_after_publish TINYINT(1) NOT NULL DEFAULT 1,
  shuffle_questions TINYINT(1) NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_exam_course FOREIGN KEY (course_id) REFERENCES courses(id) ON DELETE CASCADE,
  CONSTRAINT fk_exam_instructor FOREIGN KEY (instructor_id) REFERENCES users(id),
  INDEX idx_exam_course (course_id),
  INDEX idx_exam_instructor (instructor_id),
  INDEX idx_exam_status_window (status, start_time, end_time)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS exam_assignments (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  exam_id BIGINT UNSIGNED NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  assigned_by BIGINT UNSIGNED NULL,
  assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_exam_assignment (exam_id, user_id),
  CONSTRAINT fk_ea_exam FOREIGN KEY (exam_id) REFERENCES exams(id) ON DELETE CASCADE,
  CONSTRAINT fk_ea_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_ea_assigner FOREIGN KEY (assigned_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS exam_questions (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  exam_id BIGINT UNSIGNED NULL,
  category_id BIGINT UNSIGNED NULL,
  created_by BIGINT UNSIGNED NOT NULL,
  question_type ENUM(
    'mcq',
    'multiple_select',
    'true_false',
    'fill_blank',
    'short_answer',
    'essay',
    'matching'
  ) NOT NULL DEFAULT 'mcq',
  question_text TEXT NOT NULL,
  image_path VARCHAR(255) NULL,
  correct_answer_json JSON NULL,
  marks DECIMAL(8,2) NOT NULL DEFAULT 1.00,
  explanation TEXT NULL,
  difficulty ENUM('easy', 'medium', 'hard') NOT NULL DEFAULT 'medium',
  sort_order INT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_eq_exam FOREIGN KEY (exam_id) REFERENCES exams(id) ON DELETE CASCADE,
  CONSTRAINT fk_eq_category FOREIGN KEY (category_id) REFERENCES question_categories(id) ON DELETE SET NULL,
  CONSTRAINT fk_eq_creator FOREIGN KEY (created_by) REFERENCES users(id),
  INDEX idx_eq_exam_order (exam_id, sort_order),
  INDEX idx_eq_category (category_id),
  INDEX idx_eq_type (question_type)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS exam_options (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  question_id BIGINT UNSIGNED NOT NULL,
  option_label VARCHAR(16) NULL,
  option_text TEXT NOT NULL,
  match_target TEXT NULL,
  is_correct TINYINT(1) NOT NULL DEFAULT 0,
  sort_order INT NOT NULL DEFAULT 0,
  CONSTRAINT fk_eo_question FOREIGN KEY (question_id) REFERENCES exam_questions(id) ON DELETE CASCADE,
  INDEX idx_eo_question (question_id, sort_order)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS exam_attempts (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  exam_id BIGINT UNSIGNED NOT NULL,
  student_id BIGINT UNSIGNED NOT NULL,
  attempt_number INT UNSIGNED NOT NULL DEFAULT 1,
  started_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  expires_at DATETIME NOT NULL,
  submitted_at DATETIME NULL,
  status ENUM('in_progress', 'submitted', 'auto_submitted', 'graded', 'expired') NOT NULL DEFAULT 'in_progress',
  auto_score DECIMAL(8,2) NOT NULL DEFAULT 0.00,
  manual_score DECIMAL(8,2) NOT NULL DEFAULT 0.00,
  total_score DECIMAL(8,2) NOT NULL DEFAULT 0.00,
  client_ip VARCHAR(64) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uq_attempt_number (exam_id, student_id, attempt_number),
  CONSTRAINT fk_att_exam FOREIGN KEY (exam_id) REFERENCES exams(id) ON DELETE CASCADE,
  CONSTRAINT fk_att_student FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_att_student_exam (student_id, exam_id),
  INDEX idx_att_status_expires (status, expires_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS exam_answers (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  attempt_id BIGINT UNSIGNED NOT NULL,
  question_id BIGINT UNSIGNED NOT NULL,
  answer_json JSON NULL,
  marked_for_review TINYINT(1) NOT NULL DEFAULT 0,
  is_correct TINYINT(1) NULL,
  awarded_marks DECIMAL(8,2) NOT NULL DEFAULT 0.00,
  needs_manual_grading TINYINT(1) NOT NULL DEFAULT 0,
  instructor_feedback VARCHAR(500) NULL,
  saved_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uq_attempt_question (attempt_id, question_id),
  CONSTRAINT fk_ea_attempt FOREIGN KEY (attempt_id) REFERENCES exam_attempts(id) ON DELETE CASCADE,
  CONSTRAINT fk_ea_question FOREIGN KEY (question_id) REFERENCES exam_questions(id) ON DELETE CASCADE,
  INDEX idx_ans_manual (needs_manual_grading)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS exam_results (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  attempt_id BIGINT UNSIGNED NOT NULL UNIQUE,
  exam_id BIGINT UNSIGNED NOT NULL,
  student_id BIGINT UNSIGNED NOT NULL,
  total_marks DECIMAL(8,2) NOT NULL DEFAULT 0.00,
  obtained_marks DECIMAL(8,2) NOT NULL DEFAULT 0.00,
  percentage DECIMAL(5,2) NOT NULL DEFAULT 0.00,
  passed TINYINT(1) NOT NULL DEFAULT 0,
  grading_status ENUM('pending_review', 'graded', 'published') NOT NULL DEFAULT 'pending_review',
  instructor_feedback TEXT NULL,
  graded_by BIGINT UNSIGNED NULL,
  graded_at DATETIME NULL,
  published_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_res_attempt FOREIGN KEY (attempt_id) REFERENCES exam_attempts(id) ON DELETE CASCADE,
  CONSTRAINT fk_res_exam FOREIGN KEY (exam_id) REFERENCES exams(id) ON DELETE CASCADE,
  CONSTRAINT fk_res_student FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_res_grader FOREIGN KEY (graded_by) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_res_student_status (student_id, grading_status),
  INDEX idx_res_exam_status (exam_id, grading_status)
) ENGINE=InnoDB;

-- 3. Messaging Read Receipts Table (extends sql/communication_schema.sql)
CREATE TABLE IF NOT EXISTS message_reads (
  message_id BIGINT UNSIGNED NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  read_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (message_id, user_id),
  CONSTRAINT fk_mr_message FOREIGN KEY (message_id) REFERENCES messages(id) ON DELETE CASCADE,
  CONSTRAINT fk_mr_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 4. Community & Telegram Integration Tables
CREATE TABLE IF NOT EXISTS community_settings (
  setting_key VARCHAR(64) PRIMARY KEY,
  setting_value TEXT NOT NULL,
  updated_by BIGINT UNSIGNED NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_cs_user FOREIGN KEY (updated_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS telegram_integrations (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  integration_key VARCHAR(64) NOT NULL UNIQUE,
  display_name VARCHAR(120) NOT NULL,
  telegram_username VARCHAR(80) NOT NULL,
  telegram_url VARCHAR(255) NOT NULL,
  bot_enabled TINYINT(1) NOT NULL DEFAULT 0,
  webhook_enabled TINYINT(1) NOT NULL DEFAULT 0,
  welcome_message TEXT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS telegram_user_links (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL UNIQUE,
  telegram_chat_id VARCHAR(64) NULL,
  telegram_username VARCHAR(80) NULL,
  opt_in_notifications TINYINT(1) NOT NULL DEFAULT 0,
  verified_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_tul_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 5. Security Rate Limiting & Contact Inquiries
CREATE TABLE IF NOT EXISTS rate_limits (
  rate_key VARCHAR(128) PRIMARY KEY,
  hit_count INT UNSIGNED NOT NULL DEFAULT 1,
  window_start DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS contact_messages (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NULL,
  full_name VARCHAR(120) NOT NULL,
  email VARCHAR(160) NOT NULL,
  subject VARCHAR(160) NOT NULL,
  message TEXT NOT NULL,
  status ENUM('new', 'in_review', 'resolved') NOT NULL DEFAULT 'new',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_cm_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 6. Seed Official VistaMindora Education Telegram & Community Settings
INSERT INTO community_settings (setting_key, setting_value) VALUES
  ('brand_name', 'VistaMindora Education'),
  ('tagline', 'Learn. Discover. Inspire.'),
  ('telegram_contact_url', 'https://t.me/VistaMindora'),
  ('telegram_contact_username', '@VistaMindora'),
  ('telegram_community_url', 'https://t.me/VistaMindoraEducation'),
  ('telegram_community_username', '@VistaMindoraEducation'),
  ('community_heading', 'Join the VistaMindora Learning Community'),
  ('community_description', 'Connect with fellow learners, receive educational updates, discover learning opportunities, and grow together with VistaMindora Education.'),
  ('community_guidelines', '1. Be respectful and supportive to every learner and instructor.\n2. Share verified study resources and ask thoughtful questions.\n3. No spam, unauthorized promotions, or exam dishonesty.\n4. Protect personal privacy—never post passwords or payment receipts publicly.'),
  ('support_email', 'smdy12212722@gmail.com')
ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value);

INSERT INTO telegram_integrations (integration_key, display_name, telegram_username, telegram_url, bot_enabled, webhook_enabled, welcome_message) VALUES
  ('official_contact', 'Official Telegram Contact', '@VistaMindora', 'https://t.me/VistaMindora', 0, 0, 'Welcome to VistaMindora Education support! How can we help you learn today?'),
  ('education_community', 'Official Telegram Education Community', '@VistaMindoraEducation', 'https://t.me/VistaMindoraEducation', 0, 0, 'Welcome to the VistaMindora Education Community! Learn. Discover. Inspire.')
ON DUPLICATE KEY UPDATE telegram_username = VALUES(telegram_username), telegram_url = VALUES(telegram_url);

INSERT INTO social_media_links (platform_code, label, url, enabled, sort_order) VALUES
  ('TELEGRAM_COMMUNITY', 'Telegram Education Community', 'https://t.me/VistaMindoraEducation', 1, 1),
  ('TELEGRAM_DIRECT', 'Telegram Official Contact', 'https://t.me/VistaMindora', 1, 2)
ON DUPLICATE KEY UPDATE label = VALUES(label), url = VALUES(url), enabled = 1;

INSERT INTO question_categories (name, description) VALUES
  ('General Knowledge', 'General academic and orientation questions'),
  ('Programming & Tech', 'Software engineering, web, mobile, and databases'),
  ('Business & Finance', 'Entrepreneurship, management, and finance fundamentals')
ON DUPLICATE KEY UPDATE description = VALUES(description);
