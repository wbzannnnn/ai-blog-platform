-- Run once on an existing MySQL database before deploying this version.
-- Append the value so existing enum ordinals are preserved.
ALTER TABLE t_posts MODIFY COLUMN status
  ENUM('DRAFT','PUBLISHED','ARCHIVED','PENDING_REVIEW') NOT NULL;
