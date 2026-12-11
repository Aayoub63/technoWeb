-- Compteurs d'échecs de connexion, partagés par toutes les instances (limitation de débit).
CREATE TABLE tentative_connexion (
    cle           VARCHAR(320) PRIMARY KEY,
    echecs        INT          NOT NULL,
    debut_fenetre TIMESTAMP(6) WITH TIME ZONE NOT NULL
);
CREATE INDEX ix_tentative_connexion_debut ON tentative_connexion (debut_fenetre);
