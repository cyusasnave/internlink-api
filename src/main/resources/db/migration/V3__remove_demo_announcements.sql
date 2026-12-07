-- The two demo announcements from the seed data are not needed; remove them from existing databases.
DELETE FROM announcements
WHERE title IN (
    'Applications for the 2027 internship season are open. Most deadlines fall in January.',
    'Upload your CV as a PDF before you send applications.'
);
