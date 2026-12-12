-- Catégorie de l'objet, pour parcourir les annonces par grands rayons.
ALTER TABLE annonce ADD COLUMN categorie VARCHAR(15) DEFAULT 'AUTRE' NOT NULL;
ALTER TABLE annonce ADD CONSTRAINT ck_annonce_categorie CHECK (categorie IN
    ('MOBILIER', 'LIVRES', 'VETEMENTS', 'CUISINE', 'ENFANTS', 'SPORT', 'HIGH_TECH', 'DECORATION', 'AUTRE'));
CREATE INDEX ix_annonce_categorie ON annonce (categorie);

-- Une recherche sauvegardée garde tous les critères de la recherche d'annonces, catégorie comprise.
ALTER TABLE recherche_sauvegardee ADD COLUMN categorie VARCHAR(15);

-- Genre déclaré par le membre (facultatif) : il ne sert qu'à choisir l'avatar affiché à lui-même.
ALTER TABLE utilisateur ADD COLUMN genre VARCHAR(10);
ALTER TABLE utilisateur ADD CONSTRAINT ck_utilisateur_genre CHECK (genre IN ('FEMME', 'HOMME'));
