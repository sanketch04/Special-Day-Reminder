-- Apply before deploying the security hardening branch.
-- Existing accounts are not considered OTP-verified by default.
ALTER TABLE users
    ADD COLUMN reset_otp_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN reset_otp_attempts INT NOT NULL DEFAULT 0;
