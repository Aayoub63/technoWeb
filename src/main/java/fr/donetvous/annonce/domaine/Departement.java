package fr.donetvous.annonce.domaine;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Zone géographique : référentiel des départements, chargé par Flyway. */
@Entity
@Table(name = "departement")
public class Departement {

    @Id
    private String code;

    private String nom;

    protected Departement() {
    }

    public String getCode() {
        return code;
    }

    public String getNom() {
        return nom;
    }

    /** Libellé affiché, par exemple « 63 – Puy-de-Dôme ». */
    public String getLibelle() {
        return code + " – " + nom;
    }
}
