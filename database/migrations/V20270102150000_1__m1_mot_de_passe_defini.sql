-- M1 - Comptes ouverts avec Google : le titulaire n'a pas de mot de passe tant qu'il n'en a pas choisi un.
-- password_hash contient alors le haché d'une valeur que personne ne connaît.
ALTER TABLE users ADD COLUMN has_password boolean NOT NULL DEFAULT true;

-- Comptes existants : créés ou activés par Google (dans la même transaction que la liaison), et aucun mot
-- de passe choisi depuis.
UPDATE users u SET has_password = false
FROM oauth_identities o
WHERE o.user_id = u.id
  AND (u.created_at = o.created_at
       OR EXISTS (SELECT 1 FROM audit_logs a
                  WHERE a.entity_id = u.id::text AND a.action = 'ACCOUNT_ACTIVATED'
                    AND a.occurred_at BETWEEN o.created_at - interval '2 seconds'
                                          AND o.created_at + interval '2 seconds'))
  AND NOT EXISTS (SELECT 1 FROM audit_logs a
                  WHERE a.entity_id = u.id::text AND a.action IN ('PASSWORD_RESET', 'PASSWORD_CHANGED')
                    AND a.occurred_at >= o.created_at);
