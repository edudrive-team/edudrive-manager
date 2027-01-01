-- M1 - Droits par rôle (cahier §3.4.1). Une ligne = un droit accordé au rôle.
-- Les valeurs par défaut reprennent exactement les règles appliquées jusqu'ici.
-- Élève absent : il n'accède jamais à l'administration.
CREATE TABLE role_permissions (
    role       varchar(20) NOT NULL CHECK (role IN ('INSTRUCTOR','SECRETARY','ADMIN')),
    permission varchar(40) NOT NULL,
    PRIMARY KEY (role, permission)
);

INSERT INTO role_permissions (role, permission)
SELECT 'ADMIN', p FROM unnest(ARRAY[
    'STUDENT_READ','STUDENT_MANAGE','PACKAGE_READ','PACKAGE_ADJUST','OFFER_MANAGE','STAFF_READ',
    'STAFF_MANAGE','ACCOUNT_MANAGE','SETTINGS_READ','SETTINGS_EDIT','AUDIT_READ','ERASURE_MANAGE']) AS p;

INSERT INTO role_permissions (role, permission)
SELECT 'SECRETARY', p FROM unnest(ARRAY[
    'STUDENT_READ','STUDENT_MANAGE','PACKAGE_READ','PACKAGE_ADJUST','STAFF_READ','SETTINGS_READ']) AS p;
