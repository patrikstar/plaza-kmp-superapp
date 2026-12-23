-- It was typed as text; now it is the code of the profile's country, taken over when an application is sent. Whoever sent
-- one before that has the same country in both places.
UPDATE kyc_application SET country = 'UA' WHERE status IN ('in_review', 'approved');
UPDATE kyc_application SET country = NULL WHERE status NOT IN ('in_review', 'approved');
