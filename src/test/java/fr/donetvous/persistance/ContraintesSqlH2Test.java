package fr.donetvous.persistance;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Contraintes SQL sur H2 (mode PostgreSQL), dans le build par défaut, sans Docker. */
@SpringBootTest
@ActiveProfiles("test")
class ContraintesSqlH2Test extends ContraintesSqlCas {
}
