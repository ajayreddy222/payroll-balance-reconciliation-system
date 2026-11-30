-- V11: Remove the sample admin account seeded by V2.
-- V2 inserted admin@example.com with a known fixed password hash.
-- That account is replaced by admin@payroll.com created by DataInitializer
-- on first startup using a password supplied via configuration.
DELETE FROM users WHERE email = 'admin@example.com';
