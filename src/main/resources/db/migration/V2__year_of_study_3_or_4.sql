-- Only third- and fourth-year students use InternLink.
-- Any other stored year is cleared so the student picks Year 3 or Year 4 on their profile.
UPDATE student_profiles SET year_of_study = NULL WHERE year_of_study NOT IN (3, 4);
ALTER TABLE student_profiles
    ADD CONSTRAINT student_profiles_year_of_study_check CHECK (year_of_study IN (3, 4));
