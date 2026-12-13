package fr.donetvous.annonce.domaine;

import java.util.List;
import java.util.Optional;

import org.springframework.data.repository.Repository;

public interface DepartementRepository extends Repository<Departement, String> {

    Optional<Departement> findById(String code);

    List<Departement> findAllByOrderByCodeAsc();
}
