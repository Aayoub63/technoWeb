package fr.donetvous.commun.securite;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import org.springframework.data.domain.Persistable;

/**
 * Nombre d'échecs de connexion pour une clé (adresse IP, compte, ou les deux) dans la fenêtre en cours.
 * L'identifiant est fourni, pas généré : sans {@link Persistable}, Spring Data ferait un merge, qui écraserait
 * en silence une ligne créée au même moment par une autre requête au lieu d'échouer sur la clé primaire.
 */
@Entity
@Table(name = "tentative_connexion")
public class TentativeConnexion implements Persistable<String> {

    @Id
    private String cle;

    private int echecs;

    private Instant debutFenetre;

    @Transient
    private boolean nouvelle;

    protected TentativeConnexion() {
    }

    TentativeConnexion(String cle, Instant maintenant) {
        this.cle = cle;
        this.echecs = 1;
        this.debutFenetre = maintenant;
        this.nouvelle = true;
    }

    @Override
    public String getId() {
        return cle;
    }

    @Override
    public boolean isNew() {
        return nouvelle;
    }

    public String getCle() {
        return cle;
    }

    public int getEchecs() {
        return echecs;
    }

    public Instant getDebutFenetre() {
        return debutFenetre;
    }
}
