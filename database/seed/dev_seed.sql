-- ============================================================================
-- Development Seed Data (PostgreSQL + pgcrypto)
-- DO NOT RUN IN PRODUCTION WITH DEFAULT CREDENTIALS.
-- Passwords are stored exclusively as BCrypt ($2a$12$) hashes via pgcrypto.
-- ============================================================================

-- Sample Admin & Voters (Dev passwords: Admin@2026! and Voter@2026!)
INSERT INTO users (id, full_name, email, password_hash, enrollment_number, role, is_active, email_verified)
VALUES
    ('11111111-1111-1111-1111-111111111101', 'Prof. Kavita Namdev (Admin)', 'admin@acropolis.edu.in',
     crypt('Admin@2026!', gen_salt('bf', 12)), NULL, 'ADMIN', TRUE, TRUE),
    ('22222222-2222-2222-2222-222222222201', 'Karan Mehta', 'karan.mehta@acropolis.edu.in',
     crypt('Voter@2026!', gen_salt('bf', 12)), '0827CS241001', 'VOTER', TRUE, TRUE),
    ('22222222-2222-2222-2222-222222222202', 'Sana Khan', 'sana.khan@acropolis.edu.in',
     crypt('Voter@2026!', gen_salt('bf', 12)), '0827CS241002', 'VOTER', TRUE, TRUE),
    ('22222222-2222-2222-2222-222222222203', 'Rohan Jain', 'rohan.jain@acropolis.edu.in',
     crypt('Voter@2026!', gen_salt('bf', 12)), '0827CS241003', 'VOTER', TRUE, TRUE),
    ('22222222-2222-2222-2222-222222222204', 'Pooja Das', 'pooja.das@acropolis.edu.in',
     crypt('Voter@2026!', gen_salt('bf', 12)), '0827CS241004', 'VOTER', TRUE, TRUE),
    ('22222222-2222-2222-2222-222222222205', 'Vivek Rao', 'vivek.rao@acropolis.edu.in',
     crypt('Voter@2026!', gen_salt('bf', 12)), '0827CS241005', 'VOTER', TRUE, TRUE)
ON CONFLICT (email) DO NOTHING;

-- Sample Contestants (from Synopsis + extended competitions)
INSERT INTO contestants (id, full_name, department, study_year, description)
VALUES
    ('33333333-3333-3333-3333-333333333301', 'Riya Sharma', 'CSE', 2, 'Classical & contemporary vocalist, finalist in inter-college fest.'),
    ('33333333-3333-3333-3333-333333333302', 'Aman Verma', 'IT', 3, 'Acoustic singer-songwriter and campus music club lead.'),
    ('33333333-3333-3333-3333-333333333303', 'Neha Patel', 'ECE', 2, 'Freestyle & semi-classical performer and stage host.'),
    ('33333333-3333-3333-3333-333333333304', 'Aarav Joshi', 'CSE', 1, 'Mr. Fresher nominee — robotics enthusiast and debater.'),
    ('33333333-3333-3333-3333-333333333305', 'Devansh Kulkarni', 'ME', 1, 'Mr. Fresher nominee — state-level badminton player.'),
    ('33333333-3333-3333-3333-333333333306', 'Ananya Tiwari', 'IT', 1, 'Ms. Fresher nominee — creative designer and classical dancer.')
ON CONFLICT (id) DO NOTHING;

-- Sample Multi-Poll Competitions
INSERT INTO polls (id, title, description, category, start_time, end_time, status, created_by)
VALUES
    ('44444444-4444-4444-4444-444444444401',
     'Best Singer Competition 2026',
     'Annual Acropolis campus vocal selection competition.',
     'Cultural - Music',
     NOW() - INTERVAL '1 day',
     NOW() + INTERVAL '7 days',
     'OPEN',
     '11111111-1111-1111-1111-111111111101'),
    ('44444444-4444-4444-4444-444444444402',
     'Mr. Fresher 2026',
     'Select Mr. Fresher 2026 from first-year B.Tech. finalists.',
     'Fresher Selection',
     NOW() + INTERVAL '2 days',
     NOW() + INTERVAL '10 days',
     'SCHEDULED',
     '11111111-1111-1111-1111-111111111101'),
    ('44444444-4444-4444-4444-444444444403',
     'Talent Hunt Showcase 2025',
     'Completed talent hunt competition archive.',
     'Talent Hunt',
     NOW() - INTERVAL '30 days',
     NOW() - INTERVAL '20 days',
     'CLOSED',
     '11111111-1111-1111-1111-111111111101')
ON CONFLICT (id) DO NOTHING;

-- Poll-Contestant Assignments
INSERT INTO poll_contestants (poll_id, contestant_id)
VALUES
    ('44444444-4444-4444-4444-444444444401', '33333333-3333-3333-3333-333333333301'),
    ('44444444-4444-4444-4444-444444444401', '33333333-3333-3333-3333-333333333302'),
    ('44444444-4444-4444-4444-444444444401', '33333333-3333-3333-3333-333333333303'),
    ('44444444-4444-4444-4444-444444444402', '33333333-3333-3333-3333-333333333304'),
    ('44444444-4444-4444-4444-444444444402', '33333333-3333-3333-3333-333333333305'),
    ('44444444-4444-4444-4444-444444444403', '33333333-3333-3333-3333-333333333301'),
    ('44444444-4444-4444-4444-444444444403', '33333333-3333-3333-3333-333333333303'),
    ('44444444-4444-4444-4444-444444444403', '33333333-3333-3333-3333-333333333306')
ON CONFLICT (poll_id, contestant_id) DO NOTHING;
